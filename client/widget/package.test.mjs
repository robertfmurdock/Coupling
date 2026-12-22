import assert from 'node:assert/strict'
import {createHash} from 'node:crypto'
import {readFileSync} from 'node:fs'
import {basename, join} from 'node:path'
import {test} from 'node:test'

const directory = process.env.WIDGET_DIRECTORY
const read = name => readFileSync(join(directory, name))
const pin = bytes => 'sha256-' + createHash('sha256').update(bytes).digest('base64')

test('the operator pin covers the manifest and every published file', () => {
    const manifest = read('manifest.json')
    assert.equal(read('manifest.integrity').toString().trim(), pin(manifest))
    const {widget, disclosure, images} = JSON.parse(manifest)
    assert.equal(disclosure, 'full-json')
    assert.equal(widget.mode, 'page')
    assert.equal(widget.imports, undefined)
    assert.equal(images, undefined)
    const assets = process.env.VITE_ASSETS
    const index = readFileSync(join(assets, '..', 'index.html'), 'utf8')
    const [, version] = index.match(/window\['clientVersion'\] = "([^"]+)"/)
    const root = 'https://coupling.zegreatrob.com/widgets/current-pairs/' + version + '/'
    assert.equal(widget.security_policy.url, root + 'security.txt')
    assert.equal(widget.security_policy.integrity, pin(read('security.txt')))
    assert.equal(widget.url, root + 'index.html')
    assert.equal(widget.integrity, pin(read('index.html')))
    const page = read('index.html').toString()
    const imageSources = process.env.ENABLE_PRERELEASE_FEATURES === 'true'
        ? 'https://assets.zegreatrob.com/coupling/shared/assets/ https://avatars.githubusercontent.com'
        : 'https://avatars.githubusercontent.com'
    assert.ok(page.includes('img-src ' + imageSources + '"'))
    const [, assetRoot] = page.match(/<script>(.+?)<\/script>/)
    assert.ok(page.includes("'" + pin(assetRoot) + "'"))
    const [, map] = page.match(/<script type="importmap">(.+?)<\/script>/)
    const [, bootstrap] = page.match(/<script type="module">(.+?)<\/script>/s)
    assert.ok(page.includes("'" + pin(bootstrap) + "'"))
    const {imports, integrity} = JSON.parse(map)
    assert.ok(page.includes("'" + pin(map) + "'"))
    assert.ok(Object.keys(integrity).some(url => index.includes('assets/' + basename(url))))
    for (const url of Object.values(imports)) assert.ok(integrity[url])
    for (const [url, hash] of Object.entries(integrity)) {
        assert.equal(url, 'https://assets.zegreatrob.com/coupling/shared/assets/' + basename(url))
        assert.equal(hash, pin(readFileSync(join(assets, basename(url)))))
    }
})

test('the board embeds the exact reviewed bytes and matches the server grant', () => {
    const board = read('board.yaml').toString()
    const manifest = board.split('manifest: |\n')[1].replace(/^ {12}/gm, '')
    assert.equal(manifest, read('manifest.json').toString())
    const [grant] = JSON.parse(read('grants.json'))
    assert.equal(grant.endpoint, 'https://coupling.zegreatrob.com/api/graphql')
    assert.equal(grant.integrity, pin(manifest))
    for (const key of ['endpoint', 'resource', 'integrity']) {
        assert.ok(board.includes('          ' + key + ': ' + grant[key] + '\n'))
    }
    assert.equal(grant.page_origin, new URL(JSON.parse(manifest).widget.url).origin)
    assert.equal(grant.images_integrity, undefined)
})

test('the example restricts access to an explicitly selected viewer group', () => {
    const board = read('board.yaml').toString()
    assert.match(board, /^auth:\n/m)
    assert.match(board, /    mode: claim\n    claim: groups\n    values: \[replace-with-authorized-group\]/)
})
