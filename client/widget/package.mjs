import {createHash} from 'node:crypto'
import {mkdirSync, readFileSync, writeFileSync} from 'node:fs'
import {join} from 'node:path'

const [directory, vite, version] = process.argv.slice(2)
const root = 'https://assets.zegreatrob.com/coupling/'
const pin = bytes => 'sha256-' + createHash('sha256').update(bytes).digest('base64')
const write = (name, bytes) => writeFileSync(join(directory, name), bytes)

mkdirSync(directory, {recursive: true})
const graph = JSON.parse(readFileSync(join(vite, 'widget-graph.json')))
const [entry, ...imports] = graph.map(([file, mapping]) => ({
    ...mapping,
    url: root + 'shared/' + file,
    integrity: pin(readFileSync(join(vite, file))),
}))
const policy = readFileSync('security.txt')
write('security.txt', policy)
const manifest = JSON.stringify({
    widget: {
        ...entry,
        imports,
        security_policy: {
            url: root + version + '/widgets/current-pairs/security.txt',
            integrity: pin(policy),
        },
    },
    disclosure: 'full-json',
    images: {
        origins: ['https://avatars.githubusercontent.com'],
        reason: 'Show player portraits using numeric GitHub user IDs from saved avatar URLs.',
    },
}, null, 2) + '\n'
write('manifest.json', manifest)
const integrity = pin(manifest)
const endpoint = 'https://prerelease.coupling.zegreatrob.com/api/graphql'
const resource = 'replace-with-party-id'
write('manifest.integrity', integrity + '\n')
write('grants.json', JSON.stringify([{endpoint, resource, integrity, credential: 'coupling'}], null, 2) + '\n')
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
