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

// The app uses external CDN URLs. The widget pins local builds of the same
// imports, including explicit named exports for CommonJS packages.
async function collectWidgetImports(context, entry, cdnSettings, packages) {
    const modules = new Set([entry.id])
    for (const id of modules) {
        const module = id === entry.id ? entry : await context.load({id, resolveDependencies: true})
        for (const dependency of [...module.importedIds, ...module.dynamicallyImportedIds]) {
            if (!Object.hasOwn(cdnSettings, dependency)) modules.add(dependency)
        }
        if (!module.importedIds.some(name => Object.hasOwn(cdnSettings, name))) continue
        for (const statement of context.parse(module.code).body) {
            if (statement.type !== "ImportDeclaration") continue
            const name = statement.source.value
            if (!Object.hasOwn(cdnSettings, name)) continue
            const bindings = packages.get(name) ?? new Set()
            for (const specifier of statement.specifiers) {
                if (specifier.type === "ImportNamespaceSpecifier") {
                    context.error(`Use named or default imports from ${name} in the widget (${id})`)
                }
                bindings.add(specifier.imported?.name ?? "default")
            }
            packages.set(name, bindings)
        }
    }
}

function dashboardWidgets(cdnSettings) {
    const entries = new Map()
    const packages = new Map()
    let collected = 0
    const vendor = new Map()
    return {
        name: "dashboard-widgets",
        apply: "build",
        buildStart() {
            for (const name of ["current-pairs", "contributors"]) {
                const id = path.resolve("kotlin/" + name + ".mjs")
                const reference = this.emitFile({type: "chunk", name, id, preserveSignature: "strict"})
                entries.set(id, {name, reference})
            }
        },
        transform(code, id) {
            // Kotlin re-exports the mount from the app entry. Only the widget calls it.
            if (id.endsWith("/ContributorsWidget.export.mjs")) return {code, moduleSideEffects: false}
        },
        async moduleParsed(module) {
            if (!entries.has(module.id)) return
            await collectWidgetImports(this, module, cdnSettings, packages)
            // Emit one shared adapter for the bindings required by either widget.
            if (++collected !== entries.size) return
            for (const [name, bindings] of packages) {
                const reference = this.emitFile({
                    type: "chunk", name: name.replace(/[@/]/g, "-"), id: "widget:" + name, preserveSignature: "strict",
                })
                vendor.set(name, {reference, bindings})
            }
        },
        resolveId(id) {
            if (id.startsWith("widget:")) return id
        },
        load(id) {
            if (id.startsWith("widget:")) {
                const name = id.slice(7)
                const bindings = [...vendor.get(name).bindings].sort().join(", ")
                return `export {${bindings}} from ${JSON.stringify(name)}`
            }
        },
        generateBundle(options, bundle) {
            for (const {name, reference} of entries.values()) {
                const files = new Map([[this.getFileName(reference), {name}]])
                for (const file of files.keys()) {
                    const chunk = bundle[file]
                    for (const dependency of [...chunk.imports, ...chunk.dynamicImports]) {
                        if (vendor.has(dependency)) {
                            files.set(this.getFileName(vendor.get(dependency).reference), {name: dependency})
                        } else {
                            if (!bundle[dependency]) this.error("Unpinned widget import: " + dependency)
                            files.set(dependency, {})
                        }
                    }
                }
                this.emitFile({type: "asset", fileName: name + "-graph.json", source: JSON.stringify([...files])})
            }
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
        html: {cspNonce: isServing ? undefined : "__CSP_NONCE__"},
        server: {
            port: 3000
        },
        build: {
            rollupOptions: {
                external: (id, importer) => Object.hasOwn(cdnSettings, id)
                    && !importer?.startsWith("widget:")
                    && !importer?.includes("/node_modules/react-dom/")
                    && !importer?.includes("/node_modules/react-flip-toolkit/"),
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
            dashboardWidgets(cdnSettings),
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
