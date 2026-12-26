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
window.matchMedia = () => Object.assign(new window.EventTarget(), {matches: true})
const {imports, integrity} = JSON.parse(window.document.querySelector('script[type=importmap]').textContent)
Object.assign(globalThis, {window, document: window.document, AbortController: window.AbortController, IS_JSDOM: true})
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

const player = (id, name) => ({
    __typename: 'Player', id, name, email: '', badge: 'Default', callSignAdjective: '', callSignNoun: '', unvalidatedEmails: [], pins: [],
})
const ada = player('a', 'Ada')
const lee = player('b', 'Lee')
const sam = player('c', 'Sam')
const solo = player('d', 'Alexandria Longname')
const reading = (...groups) => ({
    data: {party: {
        playerList: [player('a', 'Adele'), lee, solo],
        currentPairingSet: groups.length ? {
            __typename: 'PairingSet', id: 'rotation', partyId: 'blue', date: '2026-12-22T00:00:00Z',
            pairs: groups.map(players => ({players, pins: []})),
        } : null,
    }},
})
// DataLoader schedules the query coroutine, then React commits its result.
const settle = () => new Promise(resolve => setImmediate(() => setImmediate(resolve)))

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
    assert.ok(main.querySelector('.party-dancers'))
})

async function mount(t, ...replies) {
    t.mock.timers.enable({apis: ['setInterval', 'setTimeout', 'Date']})
    const container = window.document.querySelector('main')
    const requests = []
    const cleanup = render(container, 'blue', body => {
        requests.push(JSON.parse(body))
        return Promise.resolve(replies.shift())
    })
    t.after(cleanup)
    await settle()
    return {container, requests, cleanup, async tick(ms = 30000) {
        t.mock.timers.tick(ms)
        await settle()
    }}
}

test('status text stays black on white even when the surrounding panel is transparent', async t => {
    const {container} = await mount(t, reading())
    assert.equal(container.textContent, 'No current pairs')
    assert.equal(window.getComputedStyle(container).color, 'rgb(0, 0, 0)')
    assert.equal(window.getComputedStyle(container).backgroundColor, 'rgb(255, 255, 255)')
})

test('the packaged query selects avatar preferences and renders the saved groups', async t => {
    const {container, requests} = await mount(t, reading([ada, lee, sam], [solo]))
    assert.deepEqual(requests[0].variables, {partyId: 'blue'})
    assert.match(requests[0].query, /email/)
    assert.match(requests[0].query, /avatarType/)
    const groups = Array.from(container.querySelectorAll('[data-assigned-pair]'), group =>
        Array.from(group.querySelectorAll('[data-player-id]'), card => card.dataset.playerId))
    assert.deepEqual(groups, [['a', 'b', 'c'], ['d']])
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

const portrait = (container, name) => Array.from(container.querySelectorAll('[data-player-id]'))
    .find(card => card.textContent === name)?.querySelector('img')

for (const [reason, reply] of Object.entries({
    denial: {data: {party: null}},
    'empty player group': reading([]),
    partial: {...reading([lee]), errors: [{message: 'private'}]},
    transport: {then: (_, reject) => reject(Error('offline'))},
})) {
    test(reason + ' keeps the dance mounted until recovery', async t => {
        const {container, tick} = await mount(t, reading([ada]), reply, reply, reading())
        assert.equal(container.textContent, 'Adele')
        await tick()
        assert.doesNotMatch(container.textContent, /Adele|private|offline/)
        assert.match(container.textContent, /Pairs unavailable/)
        assert.equal(container.querySelector('a'), null)
        const dancer = portrait(container, 'rob')
        assert.ok(dancer)
        assert.ok(portrait(container, 'autumn'))
        await tick()
        assert.equal(portrait(container, 'rob'), dancer)
        await tick()
        assert.equal(container.textContent, 'No current pairs')
    })
}

test('the dance uses Coupling’s shared portraits', async t => {
    const {container} = await mount(t, {data: null})
    for (const name of ['rob', 'autumn']) {
        const url = new URL(portrait(container, name).src)
        assert.equal(url.origin, 'https://assets.zegreatrob.com')
        assert.ok(url.pathname.startsWith('/coupling/shared/assets/' + name + '-'))
        assert.ok(readFileSync(join(process.env.VITE_ASSETS, basename(url.pathname))).length)
    }
})

test('cleanup removes a paused dance and stops retries', async t => {
    t.mock.method(window, 'matchMedia', () => Object.assign(new window.EventTarget(), {matches: false}))
    const {container, requests, cleanup, tick} = await mount(t, {data: null})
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
    assert.equal(container.querySelector('[role=status]')?.textContent, 'Pairs unavailable')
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

test('cards use the current roster Gravatar and retain a retired player’s saved portrait until denial', async t => {
    const saved = 'https://example.org/avatar.png?v=2'
    const result = reading([{...ada, imageURL: saved}, {...sam, imageURL: saved}])
    result.data.party.playerList = [
        {...ada, name: 'Adele', email: 'ada@example.org', avatarType: 'Retro'},
        {...ada, name: 'Duplicate', imageURL: saved},
    ]
    const {container, tick} = await mount(t, result, {data: null})
    assert.equal(container.querySelector('[data-player-id="a"] img').src,
        'https://www.gravatar.com/avatar/5bfcf2d8e394674550332640d72db509?default=retro&s=68')
    assert.equal(container.querySelector('[data-player-id="c"] img').src, saved)
    await tick()
    assert.equal(container.querySelector('[data-player-id="a"]'), null)
    assert.equal(container.querySelector('[data-player-id="c"]'), null)
})

for (const [state, elapsed] of [['idle', 0], ['already refreshing', 30000]]) {
    test(`resuming while ${state} hides stale cards immediately with only one refresh`, async t => {
        const {container, requests, tick} = await mount(t, reading([ada]), new Promise(() => {}))
        await tick(elapsed)
        assert.equal(container.textContent, 'Adele')
        t.mock.getter(document, 'hidden', () => false)
        t.mock.timers.setTime(61000)
        document.dispatchEvent(new window.Event('visibilitychange'))
        assert.equal(container.querySelector('[role=status]')?.textContent, 'Pairs unavailable')
        await settle()
        assert.equal(requests.length, 2)
    })
}

test('a reading fetched between polls expires on its own deadline', async t => {
    const {container, tick} = await mount(t, reading([ada]), reading([lee]), new Promise(() => {}))
    await tick(10000)
    t.mock.getter(document, 'hidden', () => false)
    document.dispatchEvent(new window.Event('visibilitychange'))
    await settle()
    await tick(59999)
    assert.equal(container.textContent, 'Lee')
    await tick(1)
    assert.equal(container.querySelector('[role=status]')?.textContent, 'Pairs unavailable')
})

test('a reply delayed a full minute cannot restore expired cards', async t => {
    const pending = Promise.withResolvers()
    const {container, tick} = await mount(t, pending.promise)
    await tick(60000)
    pending.resolve(reading([lee]))
    await settle()
    assert.equal(container.querySelector('[role=status]')?.textContent, 'Pairs unavailable')
})

test('a new avatar preference replaces the previous portrait on refresh', async t => {
    const kai = {...player('e', 'Kai'), imageURL: 'https://avatars.githubusercontent.com/u/123'}
    const updated = {...kai, imageURL: null, avatarType: 'DicebearThumbs', email: 'kai@example.org'}
    const {container, tick} = await mount(t, reading([kai]), reading([updated]))
    assert.equal(container.querySelector('img').src, kai.imageURL)
    await tick()
    assert.equal(container.querySelector('img').src, 'https://api.dicebear.com/6.x/thumbs/svg/seed=kai@example.org&size=68')
})
