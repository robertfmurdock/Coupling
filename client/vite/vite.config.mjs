import fs from 'fs'
import fsp from 'fs/promises'
import path from 'path'
import {createHtmlPlugin} from 'vite-plugin-html'
import {defineConfig, loadEnv} from 'vite'
import Sonda from 'sonda/vite';
import favicons from "favicons";

async function generateFavicons() {
    const source = "kotlin/images/logo.png";
    const response = await favicons(source, {path: "/images/favicons",});
    const faviconDirectory = 'kotlin/images/favicons';
    await fsp.mkdir(faviconDirectory, {recursive: true});
    await Promise.all(
        response.images.map(
            async (image) =>
                await fsp.writeFile(path.join(faviconDirectory, image.name), image.contents),
        ),
    );
    await Promise.all(
        response.files.map(
            async (file) =>
                await fsp.writeFile(path.join(faviconDirectory, file.name), file.contents),
        ),
    );
    const htmlBasename = "index.html"
    await fsp.writeFile(path.join(faviconDirectory, htmlBasename), response.html.join("\n"));
    return response;
}

function generateCdnInformation(isServing, cdnJsonPath) {
    let cdnFile = fs.readFileSync(cdnJsonPath, {encoding: "UTF-8"});
    if (isServing) {
        cdnFile = cdnFile.replaceAll('production', 'development')
    }
    const {urls: cdnResources} = JSON.parse(
        cdnFile
            .split(/\r?\n/)
            .filter((line) => !line.includes("TRACE"))
            .join("\n")
    )
    const parsedCdnSettings = JSON.parse(fs.readFileSync('cdn.settings.json'))
    const cdnSettings = parsedCdnSettings.imports
        ? Object.fromEntries(Object.entries(parsedCdnSettings.imports).map(([key, value]) => [key, value.global]))
        : (parsedCdnSettings.imports ?? parsedCdnSettings)
    const cdnImportMap = Object.fromEntries(
        Object.keys(cdnSettings).map((key) => [key, cdnResources[key]])
    );
    return {isServing, cdnSettings, cdnImportMap};
}

// The page uses its CDN import map. The sandbox maps those same specifiers
// to pinned modules emitted from the installed packages in this build.
const widgetPackages = {
    react: "Fragment, createContext, useCallback, useLayoutEffect, useRef",
    "react/jsx-runtime": "jsx, jsxs",
    "react-dom": "flushSync",
    "react-dom/client": "createRoot",
    "@emotion/css": "css, cx",
    fitty: "default",
}

function currentPairsWidget() {
    const vendor = new Map()
    let entry
    return {
        name: "current-pairs",
        apply: "build",
        buildStart() {
            const chunk = (name, id) => this.emitFile({type: "chunk", name, id, preserveSignature: "strict"})
            entry = chunk("current-pairs", path.resolve("kotlin/current-pairs.mjs"))
            for (const name of Object.keys(widgetPackages)) {
                vendor.set(name, chunk(name.replace(/[@/]/g, "-"), "widget:" + name))
            }
        },
        resolveId(id) {
            if (id.startsWith("widget:")) return id
        },
        load(id) {
            if (id.startsWith("widget:")) {
                const name = id.slice(7)
                return `export {${widgetPackages[name]}} from "${name}"`
            }
        },
        generateBundle(options, bundle) {
            const files = new Map([[this.getFileName(entry), {}]])
            for (const file of files.keys()) {
                const chunk = bundle[file]
                for (const dependency of [...chunk.imports, ...chunk.dynamicImports]) {
                    if (vendor.has(dependency)) {
                        files.set(this.getFileName(vendor.get(dependency)), {name: dependency})
                    } else {
                        if (!bundle[dependency]) this.error("Unpinned widget import: " + dependency)
                        files.set(dependency, {})
                    }
                }
            }
            this.emitFile({type: "asset", fileName: "widget-graph.json", source: JSON.stringify([...files])})
        },
    }
}

export default defineConfig(async ({command, mode}) => {
    const isServing = command === 'serve';
    const env = loadEnv(mode, process.cwd(), '');
    const response = await generateFavicons();
    const {cdnSettings, cdnImportMap} = generateCdnInformation(isServing, env.VITE_CDN_JSON_PATH);
    return ({
        root: "kotlin",
        server: {
            port: 3000
        },
        build: {
            rollupOptions: {
                external: (id, importer) => Object.hasOwn(cdnSettings, id)
                    && !importer?.startsWith("widget:")
                    && !importer?.includes("/node_modules/react-dom/"),
                output: {
                    globals: cdnSettings,
                    codeSplitting: {
                        groups: [{
                            name: "kotlin-runtime",
                            test: /[\\/](?:kotlin-kotlin-stdlib|kotlinx-coroutines-core|kotlinx-serialization-kotlinx-serialization-(?:core|json))[\\/]/,
                            tags: ["$initial"],
                            includeDependenciesRecursively: false,
                        }],
                    },
                },
            },
        },
        assetsInclude: [
            "**/*.md"
        ],
        experimental: {
            "renderBuiltUrl": function (filename, {hostType}) {
                if (hostType === 'js') {
                    return {runtime: `window.webpackPublicPath + ${JSON.stringify(filename)}`}
                } else {
                    return {relative: true}
                }
            },
        },
        plugins: [
            currentPairsWidget(),
            createHtmlPlugin({
                template: 'index.html',
                inject: {
                    data: {
                        htmlWebpackPlugin: {
                            options: {
                                title: isServing ? 'Coupling Dev Server' : 'Coupling',
                                appMountClass: 'view-container',
                                cdnSettings: cdnSettings,
                                cdnImportMap: cdnImportMap,
                                clientVersion: env.VITE_COUPLING_CLIENT_VERSION || "unknown",
                                window: isServing ? {
                                    expressEnv: "dev",
                                    inMemory: true,
                                    auth0ClientId: "rchtRQh3yX5akg1xHMq7OomWyXBhJOYg",
                                    auth0Domain: "zegreatrob.us.auth0.com",
                                    basename: '',
                                    prereleaseMode: true,
                                } : {}
                            },
                            tags: {
                                headTags: [`<script type="module" src="./Coupling-client.mjs"></script>`, ...response.html].join('\n')
                            }
                        }
                    },
                }
            }),
            Sonda({open: false}),
        ],
    });
})
