import assert from 'node:assert/strict'
import {createHash} from 'node:crypto'
import {readFileSync, readdirSync} from 'node:fs'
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
    assert.deepEqual(images.origins, ['https://avatars.githubusercontent.com'])
    const assets = process.env.VITE_ASSETS
    const index = readFileSync(join(assets, '..', 'index.html'), 'utf8')
    const [, version] = index.match(/window\['clientVersion'\] = "([^"]+)"/)
    const root = 'https://assets.zegreatrob.com/coupling/'
    assert.equal(widget.security_policy.url, root + version + '/widgets/current-pairs/security.txt')
    assert.equal(widget.security_policy.integrity, pin(read('security.txt')))
    assert.deepEqual(readdirSync(directory).sort(),
        ['board.yaml', 'grants.json', 'manifest.integrity', 'manifest.json', 'security.txt'])
    assert.ok(widget.imports.some(file => index.includes('assets/' + basename(file.url))))
    for (const {url, integrity} of [widget, ...widget.imports]) {
        assert.equal(url, root + 'shared/assets/' + basename(url))
        assert.equal(integrity, pin(readFileSync(join(assets, basename(url)))))
    }
})

test('the board embeds the exact reviewed bytes and matches the server grant', () => {
    const board = read('board.yaml').toString()
    const manifest = board.split('manifest: |\n')[1].replace(/^ {12}/gm, '')
    assert.equal(manifest, read('manifest.json').toString())
    const [grant] = JSON.parse(read('grants.json'))
    assert.equal(grant.integrity, pin(manifest))
    for (const key of ['endpoint', 'resource', 'integrity']) {
        assert.ok(board.includes('          ' + key + ': ' + grant[key] + '\n'))
    }
    assert.equal(grant.images_integrity, undefined)
})

test('the example restricts access to an explicitly selected viewer group', () => {
    const board = read('board.yaml').toString()
    assert.match(board, /^auth:\n/m)
    assert.match(board, /    mode: claim\n    claim: groups\n    values: \[replace-with-authorized-group\]/)
})
