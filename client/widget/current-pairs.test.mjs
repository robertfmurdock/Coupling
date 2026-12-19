import assert from 'node:assert/strict'
import {createRequire} from 'node:module'
import {test} from 'node:test'
import {render} from './current-pairs.mjs'

const {JSDOM} = createRequire(import.meta.url)('jsdom')
const player = (id, name) => ({id, name})
const ada = player('a', 'Ada')
const lee = player('b', 'Lee')
const sam = player('c', 'Sam')
const solo = player('d', 'Alexandria Longname')
const reading = (...groups) => ({
    data: {party: {
        playerList: [player('a', 'Adele'), lee, solo],
        currentPairingSet: {pairs: groups.map(players => ({players}))},
    }},
})
const settle = () => new Promise(resolve => setImmediate(resolve))

async function mount(t, ...replies) {
    t.mock.timers.enable({apis: ['setInterval', 'setTimeout', 'Date']})
    const {window} = new JSDOM()
    const container = window.document.body
    const requests = []
    const cleanup = render({
        container, config: {resource: 'blue'},
        request(body) {
            requests.push(JSON.parse(body))
            return Promise.resolve(replies.shift())
        },
    })
    t.after(() => {
        cleanup()
        window.close()
    })
    await settle()
    return {container, requests, cleanup, async tick(ms = 30000) {
        t.mock.timers.tick(ms)
        await settle()
    }}
}

test('uses the selected party and overlays current names within the saved groups', async t => {
    const {container, requests} = await mount(t, reading([ada, lee, sam], [solo]))
    assert.deepEqual(requests[0].variables, {partyId: 'blue'})
    assert.doesNotMatch(requests[0].query, /email/i)
    const groups = Array.from(container.querySelectorAll('ul'), group =>
        Array.from(group.querySelectorAll('li span'), card => card.textContent))
    assert.deepEqual(groups, [['Adele', 'Lee', 'Sam'], [solo.name]])
})

test('replaces a rotation and leaves unchanged cards mounted', async t => {
    const {container, tick} = await mount(t, reading([ada]), reading([lee]), reading([lee]))
    await tick()
    const card = container.querySelector('li')
    assert.equal(card.querySelector('span').textContent, 'Lee')
    await tick()
    assert.equal(container.querySelector('li'), card)
})

for (const [reason, reply] of Object.entries({
    denial: {data: {party: null}},
    partial: {...reading([lee]), errors: [{message: 'private'}]},
    transport: {then: (_, reject) => reject(Error('offline'))},
})) {
    test(reason + ' clears the reading until an authorized empty response', async t => {
        const {container, tick} = await mount(t, reading([ada]), reply, reading())
        await tick()
        assert.equal(container.textContent, 'Pairs unavailable')
        await tick()
        assert.equal(container.textContent, 'No current pairs')
    })
}

test('a silent refresh expires the display without overlapping requests', async t => {
    const {container, requests, tick} = await mount(t, reading([ada]), new Promise(() => {}))
    await tick(60000)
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
    const cards = container.querySelectorAll('li')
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
    const document = container.ownerDocument
    Object.defineProperty(document, 'hidden', {value: false})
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
