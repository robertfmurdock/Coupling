import {createHash} from 'node:crypto'
import {mkdirSync, readFileSync, readdirSync, unlinkSync, writeFileSync} from 'node:fs'
import {join} from 'node:path'

const directory = process.argv[2]
const digest = bytes => createHash('sha256').update(bytes).digest()
const pin = hash => 'sha256-' + hash.toString('base64')
const write = (name, bytes) => writeFileSync(join(directory, name), bytes)

function artifact(source, extension) {
    const bytes = readFileSync(source)
    const hash = digest(bytes)
    const name = 'current-pairs-' + hash.toString('hex') + extension
    write(name, bytes)
    return {
        url: 'https://assets.zegreatrob.com/coupling/widgets/current-pairs/' + name,
        integrity: pin(hash),
    }
}

mkdirSync(directory, {recursive: true})
for (const file of readdirSync(directory)) {
    if (/^current-pairs-[a-f0-9]{64}\.(js|txt)$/.test(file)) unlinkSync(join(directory, file))
}
const manifest = JSON.stringify({
    widget: {
        ...artifact('current-pairs.mjs', '.js'),
        imports: [],
        security_policy: artifact('security.txt', '.txt'),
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
