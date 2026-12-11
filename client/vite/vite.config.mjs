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
                external: Object.keys(cdnSettings),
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
