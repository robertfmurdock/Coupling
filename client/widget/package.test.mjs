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
    const files = [widget, widget.security_policy, ...widget.imports]
    assert.deepEqual(readdirSync(directory).sort(),
        ['board.yaml', 'grants.json', 'manifest.json', 'manifest.integrity', ...files.map(file => basename(file.url))].sort())
    for (const {url, integrity} of files) {
        assert.equal(url, 'https://assets.zegreatrob.com/coupling/widgets/current-pairs/' + basename(url))
        assert.equal(pin(read(basename(url))), integrity)
    }
    assert.ok(widget.imports.length > 0, 'expected shared Vite chunks')
    for (const file of [widget, ...widget.imports]) {
        const name = basename(file.url)
        assert.deepEqual(read(name), readFileSync(join(process.env.VITE_ASSETS, name)))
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
