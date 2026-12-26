import assert from 'node:assert/strict'
import {once} from 'node:events'
import {createServer} from 'node:http'
import {createRequire} from 'node:module'
import {test} from 'node:test'

const require = createRequire(import.meta.url)

async function listen(server) {
    server.listen(0, '127.0.0.1')
    await once(server, 'listening')
    return 'http://127.0.0.1:' + server.address().port
}

test('each application document authorizes only its configuration and marked build output', async () => {
    const imports = '{"imports":{"react":"https://esm.sh/react?deps=a&external=b"}}'
    const unrelated = '<script>unrelated()</script>'
    await using assets = createServer((request, response) => response.end(`<html><head>
        <meta name="coupling-shared-assets" content="1"><title>App</title>
        <script type="importmap" nonce="__CSP_NONCE__">${imports}</script>
        <script type="module" nonce="__CSP_NONCE__" src="/assets/main.js"></script>
        ${unrelated}</head></html>`))
    const host = await listen(assets)
    Object.assign(process.env, require('../../../deploy/config.local.json'), {
        STAGE: 'local',
        ENABLE_PRERELEASE_FEATURES: 'false',
        DISABLE_LOGGING: 'true',
        PUBLIC_URL: 'https://app.example',
        CLIENT_URL: host + '/version',
        CLIENT_ASSETS_URL: 'https://assets.example/shared',
        WEBSOCKET_HOST: 'socket.example:8443/api/websocket',
        APP_TITLE: 'Coupling & </title><script>unexpected()</script>',
        AUTH0_CLIENT_ID: '"</script><script>unexpected()</script>',
    })
    const {createApplication} = require('../../../build/executable/app.js')
    await using app = createServer(createApplication(() => false).http)
    const base = await listen(app)

    const nonces = new Set()
    for (const path of ['/', '/welcome/']) {
        const response = await fetch(base + path)
        const html = await response.text()
        assert.equal(response.status, 200)
        assert.equal(response.headers.has('content-security-policy'), false, 'application CSP must remain report-only')
        const policy = response.headers.get('content-security-policy-report-only')
        const [scripts, ...directives] = policy.split('; ')
        assert.deepEqual(directives, [
            "default-src 'none'",
            "base-uri 'none'",
            "object-src 'none'",
            "frame-ancestors 'self'",
            "frame-src 'self' https://zegreatrob.us.auth0.com",
            "connect-src 'self' wss://socket.example:8443 https://zegreatrob.us.auth0.com https://ka-f.fontawesome.com https://www.google-analytics.com",
            "style-src 'self' 'unsafe-inline' https://assets.example https://fonts.googleapis.com https://cdnjs.cloudflare.com https://cdn.jsdelivr.net",
            "font-src 'self' https://assets.example https://fonts.gstatic.com https://ka-f.fontawesome.com",
            "img-src 'self' https: data:",
            "manifest-src https://assets.example",
            "worker-src 'none'",
        ])
        const match = /^script-src 'nonce-([A-Za-z0-9+/]{32})' 'strict-dynamic'$/.exec(scripts)
        assert.ok(match, 'expected a nonce-based report-only policy')
        const [, nonce] = match
        nonces.add(nonce)
        assert.equal(response.headers.get('cache-control'), 'no-store')
        assert.ok(html.includes(`<script nonce="${nonce}">\n    window.prereleaseMode = false;`))
        assert.ok(html.includes(`<script type="importmap" nonce="${nonce}">${imports}</script>`))
        assert.ok(html.includes(`<script type="module" nonce="${nonce}" src="https://assets.example/shared/assets/main.js"></script>`))
        assert.ok(html.includes(unrelated))
        assert.ok(html.includes('<title>Coupling &amp; &lt;/title>&lt;script>unexpected()&lt;/script></title>'))
        const [, clientId] = /window.auth0ClientId = (.*);/.exec(html)
        assert.ok(!clientId.includes('<'))
        assert.equal(JSON.parse(clientId), process.env.AUTH0_CLIENT_ID)
    }
    assert.equal(nonces.size, 2)
})
