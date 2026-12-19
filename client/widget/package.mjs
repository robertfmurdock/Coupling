import {createHash} from 'node:crypto'
import {mkdirSync, readFileSync, readdirSync, unlinkSync, writeFileSync} from 'node:fs'
import {basename, join} from 'node:path'

const [directory, vite] = process.argv.slice(2)
const digest = bytes => createHash('sha256').update(bytes).digest()
const pin = hash => 'sha256-' + hash.toString('base64')
const write = (name, bytes) => writeFileSync(join(directory, name), bytes)

function artifact(name, bytes) {
    write(name, bytes)
    return {
        url: 'https://assets.zegreatrob.com/coupling/widgets/current-pairs/' + name,
        integrity: pin(digest(bytes)),
    }
}

mkdirSync(directory, {recursive: true})
for (const file of readdirSync(directory)) {
    if (file.endsWith('.js') || /^current-pairs-[a-f0-9]{64}\.txt$/.test(file)) unlinkSync(join(directory, file))
}
const graph = JSON.parse(readFileSync(join(vite, 'widget-graph.json')))
const [entry, ...imports] = graph.map(([file, mapping]) => ({
    ...mapping,
    ...artifact(basename(file), readFileSync(join(vite, file))),
}))
const policy = readFileSync('security.txt')
const manifest = JSON.stringify({
    widget: {
        ...entry,
        imports,
        security_policy: artifact('current-pairs-' + digest(policy).toString('hex') + '.txt', policy),
    },
    disclosure: 'full-json',
    images: {
        origins: ['https://avatars.githubusercontent.com'],
        reason: 'Show player portraits using numeric GitHub user IDs from saved avatar URLs.',
    },
}, null, 2) + '\n'
write('manifest.json', manifest)
const integrity = pin(digest(manifest))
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
