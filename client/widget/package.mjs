import {createHash} from 'node:crypto'
import {mkdirSync, readFileSync, writeFileSync} from 'node:fs'
import {join} from 'node:path'

const [directory, vite, version] = process.argv.slice(2)
const root = 'https://assets.zegreatrob.com/coupling/'
const pin = bytes => 'sha256-' + createHash('sha256').update(bytes).digest('base64')
const write = (name, bytes) => writeFileSync(join(directory, name), bytes)

mkdirSync(directory, {recursive: true})
const graph = JSON.parse(readFileSync(join(vite, 'widget-graph.json')))
const scripts = graph.map(([file, {name}]) => ({
    name, url: root + 'shared/' + file, hash: pin(readFileSync(join(vite, file))),
}))
const importMap = JSON.stringify({
    imports: Object.fromEntries(scripts.filter(({name}, i) => i === 0 || name).map(({name, url}) => [name ?? 'current-pairs', url])),
    integrity: Object.fromEntries(scripts.map(({url, hash}) => [url, hash])),
})
const bootstrap = readFileSync('page.mjs', 'utf8')
const policy = readFileSync('security.txt')
const origin = 'https://prerelease.coupling.zegreatrob.com'
const base = origin + '/widgets/current-pairs/' + version + '/'
const endpoint = origin + '/api/graphql'
const resource = 'replace-with-party-id'

write('security.txt', policy)
const html = `<!doctype html>
<html lang="en">
<meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; base-uri 'none'; form-action 'none'; script-src '${pin(importMap)}' '${pin(bootstrap)}' ${root}shared/assets/; style-src 'unsafe-inline'; img-src https://avatars.githubusercontent.com">
<meta name="referrer" content="no-referrer">
<title>Current pairs</title>
<style>body { margin: 0; color: white }</style>
<script type="importmap">${importMap}</script>
<main></main>
<script type="module">${bootstrap}</script>
</html>
`
write('index.html', html)
const manifest = JSON.stringify({
    widget: {
        mode: 'page',
        url: base + 'index.html',
        integrity: pin(html),
        security_policy: {url: base + 'security.txt', integrity: pin(policy)},
    },
    disclosure: 'full-json',
}, null, 2) + '\n'
const integrity = pin(manifest)
const grant = {endpoint, resource, integrity, credential: 'coupling', page_origin: origin}
write('manifest.json', manifest)
write('manifest.integrity', integrity + '\n')
write('grants.json', JSON.stringify([grant], null, 2) + '\n')
write('board.yaml', `# yaml-language-server: $schema=https://assets.example.org/dashboard/preview/board-config.prerelease.schema.json
auth:
  issuer: https://login.example.org/
  client_id: replace-with-dashboard-client
  audience: https://dashboard-api.example.org
  authorization:
    mode: claim
    claim: groups
    values: [replace-with-authorized-group]
    match: any
boards:
  coupling:
    panels:
      - id: current-pairs
        type: widget-request
        request_widget:
          endpoint: ${endpoint}
          resource: ${resource}
          integrity: ${integrity}
          manifest: |
${manifest.replace(/^(.+)/gm, '            $1')}`)
