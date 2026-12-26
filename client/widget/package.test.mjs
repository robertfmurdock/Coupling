import assert from 'node:assert/strict'
import {createHash} from 'node:crypto'
import {readFileSync} from 'node:fs'
import {createRequire} from 'node:module'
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
    assert.ok(page.includes('img-src https:"'))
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

const require = createRequire(import.meta.url)
const dashboard = 'https://dashboard.zegreatrob.com'
const names = [['Ada', 'Leona'], ['Alexandria Montgomery', 'Kai', 'Mo'], ['Sam']]

async function mountTeamBoard(page, resources, reply, packageDir = directory) {
    const {serveDashboard} = require('@continuous-excellence/ze-great-dashboard-tools/testing/host.mjs')
    const {boards, sources} = require('yaml').parse(readFileSync(process.env.DASHBOARD_BOARD, 'utf8'))
    for (const source of Object.values(sources)) delete source.github_app
    const manifest = readFileSync(join(packageDir, 'manifest.json'), 'utf8')
    const {widget} = JSON.parse(manifest)
    const [grant] = JSON.parse(readFileSync(join(packageDir, 'grants.json')))
    const {endpoint, resource, integrity, page_origin} = grant
    const panel = boards['ze-great-team'].panels.find(panel => panel.id === 'current-pairs')
    panel.request_widget = {endpoint, resource, integrity, manifest}
    const host = await serveDashboard(resources, {
        board: {boards, sources}, prerelease: true, viewerApproval: 'public',
        grants: [grant], bearers: {[grant.credential]: 'fixture'},
    }, (url, options) => {
        if (url === endpoint) return reply()
        if (String(url).startsWith('http://127.0.0.1:')) return fetch(url, options)
        return new Response(null, {status: 503})
    })
    await serveBoardOrigin(page, host)
    for (const [url, file] of [[widget.url, 'index.html'], [widget.security_policy.url, 'security.txt']]) {
        await page.route(url, route => route.fulfill({
            path: join(packageDir, file), headers: {'access-control-allow-origin': dashboard},
        }))
    }
    await page.route('https://assets.zegreatrob.com/**', route => route.fulfill({
        path: join(process.env.VITE_ASSETS, basename(route.request().url())),
        headers: {'access-control-allow-origin': page_origin},
    }))
    resources.defer(() => page.close())
    await page.goto(dashboard)
    return page.frameLocator('iframe')
}

// Keep the publisher's exact parent origin while serving the board on loopback.
async function serveBoardOrigin(page, host) {
    await page.route(dashboard + '/**', async route => {
        const request = route.request()
        const response = await route.fetch({
            url: request.url().replace(dashboard, host),
            headers: {...request.headers(), origin: host, host: new URL(host).host},
        })
        await route.fulfill({response})
    })
}

async function checkNames(frame, visibleHeight) {
    const sizes = await frame.locator('[data-player-id]').evaluateAll(cards =>
        cards.map(card => [card.offsetWidth, card.offsetHeight]))
    for (const size of sizes) assert.deepEqual(size, sizes[0], 'card dimensions should be independent of names')
    const labels = frame.locator('[data-card-label]')
    assert.deepEqual(await labels.allTextContents(), names.flat())
    const clipped = await labels.evaluateAll((elements, height) => elements.filter(label => {
        const range = document.createRange()
        range.selectNodeContents(label)
        const {top, bottom, left, right} = range.getBoundingClientRect()
        return top < 0 || bottom > Math.min(height, innerHeight) || left < 0 || right > innerWidth
    }).map(label => label.textContent), visibleHeight)
    assert.deepEqual(clipped, [])
    const overflow = await frame.locator('main').evaluate(element =>
        [element.scrollWidth - element.clientWidth, element.scrollHeight - element.clientHeight])
    assert.deepEqual(overflow, [0, 0], 'the rotation should fit without scrolling')
}

const viewport = {width: 2115, height: 1440}
const capture = (target, name) => target.screenshot({
    path: join(directory, '../../reports/current-pairs', name + '.png'),
})

async function boardPage(browser) {
    const page = await browser.newPage({viewport, colorScheme: 'light'})
    if (process.env.PLAYWRIGHT_BROWSER === 'chromium') {
        await page.context().grantPermissions(['local-network-access'], {origin: dashboard})
    }
    await page.route('https://www.gravatar.com/**', route =>
        route.fulfill({path: '../src/jsMain/resources/images/players/autumn.png'}))
    await page.route('https://example.org/**', route =>
        route.fulfill({path: '../src/jsMain/resources/images/players/rob.png'}))
    return page
}

async function checkLoading(page, frame, panel) {
    await frame.getByRole('progressbar', {name: 'Loading page'}).waitFor({timeout: 5000})
    const first = frame.locator('[data-card-label]').first()
    await first.filter({hasText: 'autumn'}).waitFor({timeout: 5000})
    await page.emulateMedia({reducedMotion: 'reduce'})
    await first.filter({hasText: 'rob'}).waitFor({timeout: 5000})
    assert.deepEqual(await frame.locator('[data-card-label]').allTextContents(), ['rob', 'autumn'])
    await capture(panel, 'loading')
    await page.emulateMedia({reducedMotion: 'no-preference'})
}

test('the team panel replaces Coupling loading cards with equally sized player cards that fit on resize', async () => {
    await using resources = new AsyncDisposableStack()
    const browser = await require('playwright')[process.env.PLAYWRIGHT_BROWSER].launch()
    resources.defer(() => browser.close())
    const pairs = names.map(group => ({
        pins: [],
        players: group.map(name => ({
            id: name, name, email: name + '@example.org', avatarType: 'Retro', badge: 'Default',
            callSignAdjective: '', callSignNoun: '', pins: [], unvalidatedEmails: [],
        })),
    }))
    pairs[0].players[0].imageURL = 'https://example.org/saved.png'
    const party = {playerList: [], currentPairingSet: {
        __typename: 'PairingSet', id: 'rotation', partyId: 'blue', date: '2026-12-22T00:00:00Z', pairs,
    }}

    const page = await boardPage(browser)
    const loading = Promise.withResolvers()
    let reading = loading.promise
    const frame = await mountTeamBoard(page, resources, async () =>
        Response.json({data: {party: await reading}}))
    resources.defer(() => loading.resolve(null))
    const panel = page.locator('iframe')
    const slot = page.locator('[data-panel-type="widget-request"]')
    await checkLoading(page, frame, panel)
    loading.resolve(party)
    await frame.getByText('Leona').waitFor()
    assert.equal(await frame.getByRole('progressbar').count(), 0)
    const portraits = frame.locator('[data-player-id] img')
    assert.equal(await portraits.count(), names.flat().length)
    await portraits.evaluateAll(images => Promise.all(images.map(image => image.decode())))
    assert.equal(await portraits.first().getAttribute('src'), 'https://example.org/saved.png')
    assert.match(await portraits.nth(1).getAttribute('src'), /^https:\/\/www\.gravatar\.com\/avatar\//)
    await capture(panel, 'team')
    const box = await slot.boundingBox()
    const visibleHeight = Math.min(viewport.height, box.y + box.height) - (await panel.boundingBox()).y
    await checkNames(frame, visibleHeight)
    await capture(slot, 'panel')
    const scheme = await panel.evaluate(element => getComputedStyle(element).colorScheme)
    assert.equal(await frame.locator('html').evaluate(element => getComputedStyle(element).colorScheme), scheme)
    for (const element of ['body', 'main']) {
        assert.equal(await frame.locator(element).evaluate(e => getComputedStyle(e).backgroundColor), 'rgba(0, 0, 0, 0)')
    }
    const backdrops = frame.locator('[data-assigned-pair] > :first-child')
    assert.deepEqual(await backdrops.evaluateAll(elements => elements.map(e => getComputedStyle(e).backgroundColor)),
        names.map(() => 'rgba(0, 0, 0, 0)'))
    await checkBoardSizes(page, frame, slot)
    await page.addStyleTag({content: '[data-panel-type="widget-request"] { --surface-raised: #d9e6ee }'})
    await capture(panel, 'light')
    await checkResize(panel, frame)
    await page.setViewportSize({width: 1366, height: 768})
    await capture(slot, 'before-rotation')
    const first = frame.locator('[data-player-id]').first()
    const fullRosterWidth = (await first.boundingBox()).width
    reading = {...party, currentPairingSet: {...party.currentPairingSet, pairs: pairs.slice(0, 1)}}
    await frame.locator('main').evaluate(() => document.dispatchEvent(new Event('visibilitychange')))
    await frame.getByText('Sam').waitFor({state: 'detached'})
    assert.deepEqual(await frame.locator('[data-card-label]').allTextContents(), names[0])
    assert.ok((await first.boundingBox()).width > fullRosterWidth, 'a smaller rotation should use the free space')
    await page.setViewportSize(viewport)
    for (const [next, label, name] of [[null, 'Pairs unavailable', 'unavailable'], [{playerList: []}, 'No current pairs', 'empty']]) {
        reading = next
        await frame.locator('main').evaluate(() => document.dispatchEvent(new Event('visibilitychange')))
        await frame.getByText(label).waitFor()
        await capture(panel, name)
    }
})

async function checkResize(panel, frame) {
    for (const [width, height] of [[850, 500], [180, 65], [280, 300], [280, 500], [850, 500]]) {
        await panel.evaluate((iframe, [width, height]) => {
            Object.assign(iframe.style, {
                position: 'fixed', inset: '0', width: width + 'px', height: height + 'px',
                background: 'var(--surface-raised)',
            })
        }, [width, height])
        await capture(panel, height === 500 ? String(width) : `${width}x${height}`)
        await checkNames(frame, height)
    }
    await panel.evaluate(iframe => iframe.removeAttribute('style'))
}

async function checkBoardSizes(page, frame, slot) {
    const sizes = []
    for (const [width, height] of [[1366, 768], [320, 568], [390, 844], [430, 932], [1720, 1440]]) {
        await page.setViewportSize({width, height})
        if (width < 500) await slot.scrollIntoViewIfNeeded()
        await capture(slot, 'board-' + width)
        const cards = frame.locator('[data-player-id]')
        const hidden = await cards.evaluateAll(elements => Promise.all(elements.map(card =>
            new Promise(resolve => {
                const observer = new IntersectionObserver(([entry]) => {
                    observer.disconnect()
                    resolve(entry.intersectionRatio < .999 ? card.textContent : null)
                })
                observer.observe(card)
            })
        )))
        assert.deepEqual(hidden.filter(Boolean), [], 'clipped cards at ' + width)
        await checkNames(frame, height)
        sizes.push((await cards.first().boundingBox()).width)
    }
    assert.ok(sizes.at(-1) > sizes[0], 'a larger slot should show larger cards')
    await page.setViewportSize(viewport)
}

test('unavailable pairs finish the loading dance, pause and land', async t => {
    await using resources = new AsyncDisposableStack()
    const browser = await require('playwright')[process.env.PLAYWRIGHT_BROWSER].launch()
    resources.defer(() => browser.close())
    const page = await boardPage(browser)
    const reading = Promise.withResolvers()
    const frame = await mountTeamBoard(page, resources, () => reading.promise, process.env.WIDGET_PREVIEW)
    resources.defer(() => reading.resolve(Response.json({data: {party: null}})))
    const panel = page.locator('iframe')
    const first = frame.locator('[data-card-label]').first()
    await first.filter({hasText: 'autumn'}).waitFor({timeout: 5000})
    const rob = frame.locator('[data-player-id]').filter({hasText: 'rob'})
    const dancer = await rob.elementHandle()
    reading.resolve(Response.json({data: {party: null}}))
    await frame.getByText('Pairs unavailable').waitFor()
    await first.filter({hasText: 'rob'}).waitFor({timeout: 2500})
    await first.filter({hasText: 'autumn'}).waitFor({timeout: 2500})
    assert.ok(await dancer.evaluate(card => card.isConnected), 'the same cards should finish the turn')
    await frame.getByRole('button', {name: 'Pause motion'}).click()
    await capture(panel, 'paused')
    const effects = await frame.locator('main').evaluateHandle(main => {
        const animations = []
        main.addEventListener('animationstart', event => animations.push(event.animationName))
        return animations
    })
    await frame.getByRole('button', {name: 'Resume motion'}).click()
    const checkLanding = async () => {
        const box = await rob.boundingBox()
        const status = await frame.getByRole('status').boundingBox()
        assert.ok(box.width > box.height, 'Rob should land on his side')
        const autumn = await frame.locator('[data-player-id]').filter({hasText: 'autumn'}).boundingBox()
        assert.ok(autumn.x + autumn.width < status.x, 'cards should stay clear of the status')
    }
    await t.waitFor(checkLanding, {timeout: 5500})
    assert.ok((await effects.jsonValue()).includes('party-bump'))
    await capture(panel, 'landing')
    await page.emulateMedia({reducedMotion: 'reduce'})
    await frame.getByRole('button').waitFor({state: 'hidden'})
    await checkLanding()
    await capture(panel, 'landed')
    await page.setViewportSize({width: 390, height: 844})
    await checkLanding()
    await capture(panel, 'landed-compact')
})
