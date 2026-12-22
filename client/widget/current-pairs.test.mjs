import assert from 'node:assert/strict'
import {once} from 'node:events'
import {createRequire, registerHooks} from 'node:module'
import {test} from 'node:test'
import {readFileSync} from 'node:fs'
import {basename, join} from 'node:path'
import {pathToFileURL} from 'node:url'

const directory = process.env.WIDGET_DIRECTORY
const page = readFileSync(join(directory, 'index.html'), 'utf8')
const {JSDOM} = createRequire(import.meta.url)('jsdom')
const {window} = new JSDOM(page, {runScripts: 'dangerously'})
const {imports, integrity} = JSON.parse(window.document.querySelector('script[type=importmap]').textContent)
Object.assign(globalThis, {window, document: window.document, IS_JSDOM: true})
const local = url => pathToFileURL(join(process.env.VITE_ASSETS, basename(url))).href
const mappings = new Map(Object.entries(imports).map(([name, url]) => [name, local(url)]))

async function importFromPage(specifier) {
    const loaded = new Set()
    const hooks = registerHooks({
        resolve(name, context, next) {
            const url = mappings.get(name) ?? next(name, context).url
            loaded.add(url)
            return {shortCircuit: true, url}
        },
    })
    try {
        return {module: await import(specifier), loaded}
    } finally {
        hooks.deregister()
    }
}

const {module: {render}, loaded} = await importFromPage('current-pairs')

test('the widget loads only pinned files through the page import map', () => {
    const pinned = new Set(Object.keys(integrity).map(local))
    for (const url of loaded) assert.ok(pinned.has(url), 'Unpinned module ' + url)
})

const player = (id, name) => ({id, name})
const ada = player('a', 'Ada')
const lee = player('b', 'Lee')
const sam = player('c', 'Sam')
const solo = player('d', 'Alexandria Longname')
const reading = (...groups) => ({
    data: {party: {
        playerList: [player('a', 'Adele'), lee, solo, player('a', 'Duplicate')],
        currentPairingSet: {pairs: groups.map(players => ({players}))},
    }},
})
const settle = () => new Promise(resolve => setImmediate(resolve))

test('the built page exchanges the selected party and its reading over the Dashboard port', {timeout: 3000}, async t => {
    const greeting = t.mock.fn()
    globalThis.parent = {postMessage: greeting}
    t.after(() => {
        window.dispatchEvent(new window.Event('pagehide'))
        delete globalThis.parent
    })
    const bootstrap = document.querySelector('script[type=module]').textContent
    await importFromPage('data:text/javascript,' + encodeURIComponent(bootstrap))
    assert.equal(greeting.mock.callCount(), 1)
    const [hello, origin, [port]] = greeting.mock.calls[0].arguments
    t.after(() => port.close())
    assert.equal(hello, 'widget-page-v1')
    assert.equal(origin, 'https://dashboard.zegreatrob.com')

    port.postMessage({resource: 'green'})
    assert.deepEqual(await once(port, 'message'), ['ready'])
    const [request] = await once(port, 'message')
    assert.equal(request.type, 'request')
    assert.ok(Number.isSafeInteger(request.id))
    assert.deepEqual(JSON.parse(request.body).variables, {partyId: 'green'})
    port.postMessage({reply: request.id + 1, result: reading([sam])})
    port.postMessage({reply: request.id, result: reading([lee])})
    const main = document.querySelector('main')
    await t.waitFor(() => assert.equal(main.textContent, 'Lee'))

    t.mock.getter(document, 'hidden', () => false)
    document.dispatchEvent(new window.Event('visibilitychange'))
    const [refresh] = await once(port, 'message')
    port.postMessage({reply: refresh.id, failed: true})
    await t.waitFor(() => assert.match(main.textContent, /Pairs unavailable/))
    assert.equal(!!main.querySelector('.party-dancers'), process.env.ENABLE_PRERELEASE_FEATURES === 'true')
})

function mount(t, ...replies) {
    return mountWidget(t, false, ...replies)
}

async function mountWidget(t, prereleaseMode, ...replies) {
    t.mock.timers.enable({apis: ['setInterval', 'setTimeout', 'Date']})
    const container = window.document.querySelector('main')
    const requests = []
    const cleanup = render({
        container, config: {resource: 'blue', prereleaseMode},
        request(body) {
            requests.push(JSON.parse(body))
            return Promise.resolve(replies.shift())
        },
    })
    t.after(cleanup)
    await settle()
    return {container, requests, cleanup, async tick(ms = 30000) {
        t.mock.timers.tick(ms)
        await settle()
    }}
}

test('the built page shows status text in black on a white background', async t => {
    const {container} = await mount(t, reading())
    assert.equal(container.textContent, 'No current pairs')
    assert.equal(window.getComputedStyle(container).color, 'rgb(0, 0, 0)')
    assert.equal(window.getComputedStyle(document.body).backgroundColor, 'rgb(255, 255, 255)')
})

test('uses the selected party and overlays current names within the saved groups', async t => {
    const {container, requests} = await mount(t, reading([ada, lee, sam], [solo]))
    assert.deepEqual(requests[0].variables, {partyId: 'blue'})
    assert.doesNotMatch(requests[0].query, /email/i)
    const groups = Array.from(container.querySelectorAll('[data-assigned-pair]'), group =>
        Array.from(group.querySelectorAll('[data-player-id]'), card => card.textContent))
    assert.deepEqual(Array.from(container.querySelectorAll('[data-player-id]'), card => card.dataset.playerId), ['a', 'b', 'c', 'd'])
    assert.deepEqual(groups, [['Adele', 'Lee', 'Sam'], [solo.name]])
})

test('replaces a rotation and leaves unchanged cards mounted', async t => {
    const {container, tick} = await mount(t, reading([ada]), reading([lee]), reading([lee]))
    assert.equal(container.textContent, 'Adele')
    await tick()
    const card = container.querySelector('[data-player-id]')
    assert.equal(card.textContent, 'Lee')
    await tick()
    assert.equal(container.querySelector('[data-player-id]'), card)
})

for (const [reason, reply] of Object.entries({
    denial: {data: {party: null}},
    partial: {...reading([lee]), errors: [{message: 'private'}]},
    transport: {then: (_, reject) => reject(Error('offline'))},
})) {
    test(reason + ' keeps the prerelease dance mounted until recovery', async t => {
        const {container, tick} = await mountWidget(t, true, reading([ada]), reply, reply, reading())
        assert.equal(container.textContent, 'Adele')
        await tick()
        assert.doesNotMatch(container.textContent, /Adele|private|offline/)
        assert.match(container.textContent, /Pairs unavailable/)
        assert.equal(container.querySelector('a'), null)
        const dancer = container.querySelector('.rob img')
        assert.ok(dancer)
        assert.ok(container.querySelector('.autumn img'))
        await tick()
        assert.equal(container.querySelector('.rob img'), dancer)
        await tick()
        assert.equal(container.textContent, 'No current pairs')
    })

    test(reason + ' clears the reading until an authorized empty response', async t => {
        const {container, tick} = await mount(t, reading([ada]), reply, reading())
        assert.equal(container.textContent, 'Adele')
        await tick()
        assert.equal(container.textContent, 'Pairs unavailable')
        await tick()
        assert.equal(container.textContent, 'No current pairs')
    })
}

test('the dance uses Coupling’s shared portraits', async t => {
    const {container} = await mountWidget(t, true, {data: null})
    for (const name of ['rob', 'autumn']) {
        const url = new URL(container.querySelector('.' + name + ' img').src)
        assert.equal(url.origin, 'https://assets.zegreatrob.com')
        assert.ok(url.pathname.startsWith('/coupling/shared/assets/' + name + '-'))
        assert.ok(readFileSync(join(process.env.VITE_ASSETS, basename(url.pathname))).length)
    }
})

test('cleanup removes a paused dance and stops retries', async t => {
    const {container, requests, cleanup, tick} = await mountWidget(t, true, {data: null})
    container.querySelector('button').click()
    await settle()
    assert.match(container.textContent, /Resume motion/)
    cleanup()
    await tick()
    assert.equal(container.textContent, '')
    assert.equal(requests.length, 1)
})

test('a silent refresh expires the display without overlapping requests', async t => {
    const {container, requests, tick} = await mount(t, reading([ada]), new Promise(() => {}))
    await tick(59999)
    assert.equal(container.textContent, 'Adele')
    await tick(1)
    assert.equal(requests.length, 2)
    assert.equal(container.textContent, 'Pairs unavailable')
})

test('cleanup stops polling and ignores an outstanding result', async t => {
    const pending = Promise.withResolvers()
    const {container, requests, tick, cleanup} = await mount(t, pending.promise)
    cleanup()
    pending.resolve(reading([ada]))
    await tick()
    assert.equal(requests.length, 1)
    assert.equal(container.textContent, '')
})

test('only a successful numeric GitHub avatar replaces the local fallback', async t => {
    const github = { ...player('e', 'Kai'), imageURL: 'https://avatars.githubusercontent.com/u/123?v=4' }
    const unsafe = { ...sam, imageURL: 'https://avatars.githubusercontent.com/u/raw@example.org' }
    const {container, tick} = await mount(t, reading([github, unsafe, {...lee, imageURL: github.imageURL}]), {data: null})
    const cards = container.querySelectorAll('[data-player-id]')
    assert.equal(container.querySelectorAll('img').length, 1)
    const image = cards[0].querySelector('img')
    assert.equal(image.hidden, true)
    image.dispatchEvent(new container.ownerDocument.defaultView.Event('load'))
    assert.equal(image.hidden, false)
    assert.equal(image.src, 'https://avatars.githubusercontent.com/u/123')
    await tick()
    assert.equal(container.querySelector('img'), null)
})

test('resuming after sleep hides stale cards before awaiting a new reading', async t => {
    const {container, requests} = await mount(t, reading([ada]), new Promise(() => {}))
    assert.equal(container.textContent, 'Adele')
    const document = container.ownerDocument
    t.mock.getter(document, 'hidden', () => false)
    t.mock.timers.setTime(61000)
    document.dispatchEvent(new document.defaultView.Event('visibilitychange'))
    assert.equal(container.textContent, 'Pairs unavailable')
    assert.equal(requests.length, 2)
})

test('a reply delayed a full minute cannot restore expired cards', async t => {
    const pending = Promise.withResolvers()
    const {container, tick} = await mount(t, pending.promise)
    await tick(60000)
    pending.resolve(reading([lee]))
    await settle()
    assert.equal(container.textContent, 'Pairs unavailable')
})

test('a new portrait must load before replacing the same player’s fallback', async t => {
    const kai = id => ({...player('e', 'Kai'), imageURL: 'https://avatars.githubusercontent.com/u/' + id})
    const {container, tick} = await mount(t, reading([kai(1)]), reading([kai(2)]))
    container.querySelector('img').dispatchEvent(new window.Event('load'))
    await tick()
    assert.equal(container.querySelector('img').hidden, true)
})
