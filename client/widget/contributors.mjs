import {createHash} from 'node:crypto'
import {copyFileSync, mkdirSync, readFileSync, rmSync, writeFileSync} from 'node:fs'
import {join} from 'node:path'

const [directory, vite, base] = process.argv.slice(2)
const root = new URL(base)
if (root.protocol !== 'https:' || !base.endsWith('/') || root.search || root.hash || root.username || root.password)
    throw new Error('Use an HTTPS widget directory ending in / without credentials, query or fragment')

const files = join(directory, 'public')
const assets = join(files, 'assets')
rmSync(assets, {recursive: true, force: true})
mkdirSync(assets, {recursive: true})
const pin = bytes => 'sha256-' + createHash('sha256').update(bytes).digest('base64')
const write = (file, text) => writeFileSync(join(directory, file), text)
function publish(source, file) {
    copyFileSync(source, join(files, file))
    return {url: new URL(file, root).href, integrity: pin(readFileSync(source))}
}

const graph = JSON.parse(readFileSync(join(vite, 'contributors-graph.json')))
const [entry, ...imports] = graph.map(([file, {name}]) => ({
    ...publish(join(vite, file), file), name: name === 'contributors' ? undefined : name,
}))
copyFileSync('../src/jsMain/resources/images/overlay.png', join(assets, 'overlay.png'))

const manifest = JSON.stringify({
    widget: {...entry, imports, security_policy: publish('contributors.txt', 'security.txt')},
    disclosure: 'full-json',
    images: {
        origins: [root.origin, 'https://www.gravatar.com', 'https://avatars.githubusercontent.com',
            'https://api.dicebear.com', 'https://api.multiavatar.com', 'https://robohash.org'],
        reason: 'Card artwork and player portraits. URLs may include player names, email addresses or their hashes.',
    },
}, null, 2) + '\n'
const integrity = pin(manifest)
const endpoint = 'https://coupling.zegreatrob.com/api/graphql'
const resource = 'replace-with-party-id'
const projection = ['headSha', 'author', 'coAuthors']
const source = {type: 'github-actions', repo: 'example/project', branch: 'main'}
const pipeline = 'build.yml'
write('manifest.json', manifest)
write('manifest.integrity', integrity + '\n')
write('grants.json', JSON.stringify([{
    board: 'team', panel: 'build', endpoint, resource, integrity, credential: 'coupling',
    transfer: {projection, source, pipeline}, share_reads: true,
}], null, 2) + '\n')
write('board.yaml', `auth:
  issuer: https://login.example.org/
  client_id: replace-with-dashboard-client
  audience: https://dashboard-api.example.org
  authorization:
    mode: claim
    claim: groups
    values: [replace-with-authorized-group]
    match: any
sources:
  github: ${JSON.stringify(source)}
boards:
  team:
    panels:
      - id: build
        type: pipeline-status
        label: Build
        source: github
        pipeline: ${pipeline}
        contributors: true
        contributor_display: status
        detail_placement: beside-status
        density: compact
        position: { x: 0, y: 0, w: 2, h: 5 }
        detail_widget:
          label: Players
          transfer: ${JSON.stringify(projection)}
          request:
            endpoint: ${endpoint}
            resource: ${resource}
            integrity: ${integrity}
            manifest: |
${manifest.replace(/^(.+)/gm, '              $1')}`)
