import assert from 'node:assert/strict'
import {once} from 'node:events'
import {createServer} from 'node:http'
import {createRequire} from 'node:module'
import {test} from 'node:test'

const require = createRequire(import.meta.url)
const dashboard = 'https://dashboard.zegreatrob.com'

async function listen(server) {
    server.listen(0, '127.0.0.1')
    await once(server, 'listening')
    return 'http://127.0.0.1:' + server.address().port
}

test('the route preserves pinned bytes and restricts framing to Dashboard with prerelease features off', async () => {
    const files = [
        ['index.html', 'text/html', '<main>Pairs – café</main>\n'],
        ['security.txt', 'text/plain', 'Current Pairs\n'],
    ]
    const published = new Map(files.map(([file, , body]) => ['/coupling/1.2.3/widgets/current-pairs/' + file, body]))
    await using assets = createServer((request, response) => {
        const body = published.get(request.url)
        if (body === undefined) return response.writeHead(403).end()
        response.end(body)
    })
    Object.assign(process.env, require('../../../deploy/config.local.json'), {
        STAGE: 'local',
        ENABLE_PRERELEASE_FEATURES: 'false',
        DISABLE_LOGGING: 'true',
        CLIENT_ASSETS_URL: await listen(assets) + '/coupling/shared',
    })
    const {createApplication} = require('../../../build/executable/app.js')
    await using app = createServer(createApplication(() => false).http)
    const base = await listen(app) + '/widgets/current-pairs/'

    for (const [file, type, body] of files) {
        const response = await fetch(base + '1.2.3/' + file, {redirect: 'error', headers: {Origin: dashboard}})
        assert.equal(response.status, 200)
        assert.equal(response.headers.get('access-control-allow-origin'), dashboard)
        assert.equal(response.headers.get('content-security-policy'), 'frame-ancestors ' + dashboard)
        assert.equal(response.headers.get('cache-control'), 'no-store')
        assert.equal(response.headers.get('referrer-policy'), 'no-referrer')
        assert.equal(response.headers.get('x-content-type-options'), 'nosniff')
        assert.equal(response.headers.get('content-type').split(';')[0], type)
        assert.deepEqual(Buffer.from(await response.arrayBuffer()), Buffer.from(body))
    }
    const other = await fetch(base + '1.2.3/index.html', {headers: {Origin: 'https://other.example'}})
    assert.equal(other.headers.get('access-control-allow-origin'), dashboard)
    assert.equal((await fetch(base + '1.2.2/index.html')).status, 404)
})
