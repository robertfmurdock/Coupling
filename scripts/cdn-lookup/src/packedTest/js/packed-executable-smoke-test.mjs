import {execFileSync} from "node:child_process"
import {readFileSync, mkdirSync, rmSync, writeFileSync} from "node:fs"
import path from "node:path"

const [archive, fixture] = process.argv.slice(2)
const files = new Set(execFileSync("tar", ["-tzf", archive], {encoding: "utf8"}).trim().split("\n"))
for (const required of ["package/package.json", "package/README.md", "package/kotlin/bin/cdn-lookup",
    "package/kotlin/Coupling-scripts-cdn-lookup.mjs"]) {
    if (!files.has(required)) throw new Error(`Missing package file: ${required}`)
}
for (const file of files) {
    if (["package/package.json", "package/README.md", "package/kotlin/bin/cdn-lookup"].includes(file)) continue
    if (!/^package\/kotlin\/[^/]+\.mjs(\.map)?$/.test(file)) throw new Error(`Unexpected package file: ${file}`)
    const paired = file.endsWith(".map") ? file.slice(0, -4) : file + ".map"
    if (!files.has(paired)) throw new Error(`Missing package file: ${paired}`)
}

rmSync(fixture, {recursive: true, force: true})
mkdirSync(fixture, {recursive: true})
writeFileSync(
    path.join(fixture, "package.json"),
    JSON.stringify({private: true, dependencies: {"resolve-pkg": "3.0.1"}}),
)
execFileSync("npm", ["install", "--ignore-scripts", archive], {cwd: fixture, stdio: "pipe"})

const binary = path.join(fixture, "node_modules", ".bin", "cdn-lookup")
const manifest = JSON.parse(readFileSync(
    path.join(fixture, "node_modules", "@continuous-excellence", "cdn-lookup", "package.json"),
))
const version = execFileSync(binary, ["--version"], {cwd: fixture, encoding: "utf8"}).trim()
if (version !== `cdn-lookup version ${manifest.version}`) {
    throw new Error(`Expected installed CLI version ${manifest.version}, got ${version}`)
}
const help = execFileSync(binary, ["--help"], {cwd: fixture, encoding: "utf8"})
if (!help.includes("--config")) throw new Error(`Missing config option in help: ${help}`)

writeFileSync(path.join(fixture, "cdn-settings.json"), JSON.stringify({
    profiles: {example: {external: ["react"]}},
    imports: {"resolve-pkg": {profile: "example"}},
}))
const output = execFileSync(binary, ["--config", "./cdn-settings.json", "--provider", "esm.sh",
    "--output", "json", "resolve-pkg"], {cwd: fixture, encoding: "utf8"})
const result = JSON.parse(output)
if (result.urls["resolve-pkg"] !== "https://esm.sh/resolve-pkg@3.0.1?external=react") {
    throw new Error(`Unexpected lookup result: ${output}`)
}
