import assert from 'node:assert/strict'
import {createHash} from 'node:crypto'
import {readFileSync, readdirSync} from 'node:fs'
import {createRequire} from 'node:module'
import {basename, join} from 'node:path'
import {test} from 'node:test'

const require = createRequire(import.meta.url)
const pin = bytes => 'sha256-' + createHash('sha256').update(bytes).digest('base64')
const capture = (target, name) => target.screenshot({
    path: join(contributorsDirectory, '../../reports/contributors', name + '.png'),
})
const firstSha = 'a'.repeat(40)
const secondSha = 'b'.repeat(40)
const wide = {x: 0, y: 0, w: 6, h: 10}
const viewports = [{width: 1280, height: 720}, {width: 390, height: 844}]

function workflow(sha, id) {
    return Response.json({workflow_runs: [{
        id, name: 'Build', head_sha: sha, head_branch: 'main',
        status: 'completed', conclusion: id === 2 ? 'failure' : 'success',
        html_url: 'https://github.com/example/project/actions/runs/' + id,
        head_commit: {id: sha, author: {name: 'Ada'}, message: 'Build\n\nCo-authored-by: Lee <lee@example.org>'},
    }]})
}

const contributorsDirectory = process.env.CONTRIBUTORS_DIRECTORY
const artifact = name => readFileSync(join(contributorsDirectory, name), 'utf8')
const {parse} = require('yaml')
const {serveDashboard} = require('@continuous-excellence/ze-great-dashboard-tools/testing/host.mjs')
const manifest = artifact('manifest.json')
const {widget} = JSON.parse(manifest)
const root = new URL('./', widget.security_policy.url).href
const [grant] = JSON.parse(artifact('grants.json'))

test('the contributor package pins every module and leaves image approval to the operator', () => {
    assert.equal(grant.integrity, pin(manifest))
    assert.equal(artifact('manifest.integrity').trim(), grant.integrity)
    assert.equal(grant.images_integrity, undefined)
    assert.equal(parse(artifact('board.yaml')).auth.authorization.mode, 'claim')
    for (const item of [widget, ...widget.imports, widget.security_policy]) {
        assert.ok(item.url.startsWith(root))
        assert.equal(pin(artifact('public/' + item.url.slice(root.length))), item.integrity)
    }
})

test('the application and Current Pairs never import the contributor renderer', () => {
    const assets = process.env.VITE_ASSETS
    const scripts = readdirSync(assets).filter(file => file.endsWith('.js'))
    const source = file => readFileSync(join(assets, file), 'utf8')
    const renderer = scripts.find(file => source(file).includes('query DashboardRoster('))
    assert.ok(renderer)
    const entry = basename(widget.url)
    const packaged = new Set([entry, ...widget.imports.map(file => basename(file.url))])
    assert.ok(packaged.has(renderer))
    const outside = scripts.filter(file => !packaged.has(file) && source(file).includes(renderer))
    assert.deepEqual(outside, [])
    for (const file of [join(assets, '..', 'index.html'), join(process.env.WIDGET_DIRECTORY, 'index.html')]) {
        const html = readFileSync(file, 'utf8')
        assert.ok(!html.includes(entry) && !html.includes(renderer))
    }
})

async function widgetPage(resources) {
    const browser = await require('playwright')[process.env.PLAYWRIGHT_BROWSER].launch()
    resources.defer(() => browser.close())
    const page = await browser.newPage({viewport: viewports[0]})
    await page.route('https://www.gravatar.com/**', route =>
        route.fulfill({path: '../src/jsMain/resources/images/players/autumn.png'}))
    await page.route('https://avatars.githubusercontent.com/**', route =>
        route.fulfill({path: '../src/jsMain/resources/images/players/rob.png'}))
    page.setDefaultTimeout(8000)
    await page.route(root + '**', route => route.fulfill({
        path: join(contributorsDirectory, 'public', route.request().url().slice(root.length)),
        headers: {'access-control-allow-origin': '*'},
    }))
    return page
}

async function buildBoard(resources, preview, service) {
    const {sources, boards} = parse(artifact('board.yaml'))
    const {panels} = boards.team
    boards.team.refresh = '30s'
    const [build] = panels
    build.refresh = '3s'
    if (service.position) {
        build.position = service.position
        delete build.density
    }
    if (service.checks) build.github_checks = {names: service.checks, progress: ['Gradle']}
    assert.equal(build.detail_widget.request.manifest, manifest)
    if (!preview) {
        delete build.detail_widget
        delete build.contributor_display
        delete build.detail_placement
    } else if (service.namesOnly) build.detail_widget.transfer = ['author', 'coAuthors']
    if (!service.namesOnly) panels.push({...build, id: 'release', label: 'Release', pipeline: 'release.yml', position: {...build.position, x: 6}})
    const host = await serveDashboard(resources, {
        board: {sources, boards}, prerelease: preview, viewerApproval: preview ? 'public' : undefined,
        grants: preview ? panels.map(({id, pipeline}) => ({
            ...grant, panel: id,
            // Approve the synthetic build fixture alone, even when another panel shares its roster.
            ...(id === 'build' ? {images_integrity: grant.integrity} : {}),
            transfer: {...grant.transfer, pipeline, projection: build.detail_widget.transfer},
        })) : undefined,
        bearers: preview ? {coupling: 'synthetic'} : undefined,
    }, (url, options) => {
        if (url === grant.endpoint) return service.query(JSON.parse(options.body))
        if (String(url).includes('/build.yml/runs')) return workflow(service.sha, 1)
        if (String(url).includes('/release.yml/runs')) return workflow(secondSha, 2)
        if (service.checks && String(url).includes('/check-runs')) {
            const runs = service.checks.map((name, index) => ({
                name, id: index + 1, head_sha: service.sha, status: 'completed', conclusion: 'success',
                app: null, output: {title: null, summary: null},
            }))
            return Response.json({total_count: runs.length, check_runs: runs})
        }
        return Response.json({jobs: []})
    })
    const page = await widgetPage(resources)
    await page.addInitScript(() => {
        window.blockedPortraits = []
        document.addEventListener('securitypolicyviolation', event => {
            if (event.effectiveDirective === 'img-src') window.blockedPortraits.push(event.blockedURI)
        })
    })
    await page.clock.install()
    await page.goto(host)
    return page
}

test('the native build remains available without the preview', async () => {
    await using resources = new AsyncDisposableStack()
    const page = await buildBoard(resources, false, {sha: firstSha, position: wide})
    const slot = page.locator('#panel-build')
    await slot.getByText(/Ada/).first().waitFor({state: 'attached'})
    for (const size of viewports) {
        await page.setViewportSize(size)
        await capture(slot, 'before-' + size.width)
    }
    assert.equal(await page.locator('iframe').count(), 0)
})

const roster = ['Ada', 'Lee', 'Alexandria Montgomery', 'Kai'].map((name, i) => ({
    __typename: 'Player', id: 'p' + i, name, email: 'player' + i + '@example.org', avatarType: 'Retro',
    imageURL: i === 3 ? 'https://avatars.githubusercontent.com/u/1' : null,
    badge: 'Default', callSignAdjective: '', callSignNoun: '', unvalidatedEmails: [],
}))

test('unmounting the packaged module stops the shared roster subscription', async () => {
    await using resources = new AsyncDisposableStack()
    const page = await widgetPage(resources)
    const imports = Object.fromEntries(widget.imports.filter(file => file.name).map(file => [file.name, file.url]))
    const preview = 'https://preview.invalid/'
    await page.route(preview, route => route.fulfill({
        contentType: 'text/html',
        body: `<script type="importmap">${JSON.stringify({imports})}</script><main></main>`,
    }))
    await page.goto(preview)
    await page.setViewportSize({width: 600, height: 240})
    await page.evaluate(async ({url, roster, resource, headSha}) => {
        const {render} = await import(url)
        const contributors = [{playerId: 'p2'}, {playerId: 'p3'}]
        window.unmount = render({
            container: document.querySelector('main'), config: {resource}, data: {headSha},
            request: async () => ({data: {party: {contributionReportByHash: {contributors}}}}),
            watch: (_, receive) => {
                receive({state: 'received', result: {data: {party: {playerList: roster}}}})
                return () => { window.stopped = true }
            },
        })
    }, {url: widget.url, roster, resource: grant.resource, headSha: firstSha})
    const cards = page.locator('[data-player-id]')
    await page.getByRole('listitem', {name: 'Contributor, Kai'}).waitFor()
    await capture(page, 'standalone')
    await page.evaluate(() => window.unmount())
    await page.waitForFunction(() => window.stopped)
    assert.equal(await cards.count(), 0)
})

test('two builds share players and refresh only the changed contribution', {timeout: 45000}, async () => {
    await using resources = new AsyncDisposableStack()
    const players = Promise.withResolvers()
    const delayed = Promise.withResolvers()
    resources.defer(() => players.resolve())
    resources.defer(() => delayed.resolve())
    const calls = []
    let playerList = roster
    const next = 'c'.repeat(40)
    const missing = 'd'.repeat(40)
    const service = {
        sha: firstSha,
        position: wide,
        async query({operationName, variables}) {
            const {partyId, hash} = variables
            calls.push([operationName, partyId, hash])
            if (operationName === 'DashboardRoster') {
                await players.promise
                return Response.json({data: {party: {playerList}}})
            }
            if (hash === next) await delayed.promise
            if (hash === missing) return Response.json({errors: [{message: 'Unavailable'}]})
            const ids = hash === firstSha ? ['p2', 'p3'] : ['p1']
            const contributors = ids.map(playerId => ({playerId}))
            return Response.json({data: {party: {contributionReportByHash: {contributors}}}})
        },
    }
    const page = await buildBoard(resources, true, service)
    const first = page.frameLocator('#panel-build iframe')
    const second = page.frameLocator('#panel-release iframe')
    await Promise.all(['build', 'release'].map(id =>
        page.locator('#panel-' + id).getByText('Shared waiting').waitFor()))
    await Promise.all([first, second].map(frame => frame.getByRole('listitem', {name: 'Author, Ada'}).waitFor()))
    players.resolve()
    await first.getByText('Alexandria Montgomery').waitFor()
    const recorded = first.getByRole('listitem', {name: 'Contributor, Kai'})
    assert.doesNotMatch(await recorded.innerText(), /Contributor/)
    const denied = second.getByRole('listitem', {name: 'Contributor, Lee'})
    await denied.waitFor()
    const lookup = hash => ['DashboardContributors', grant.resource, hash]
    const shared = ['DashboardRoster', grant.resource, undefined]
    assert.deepEqual(calls.slice().sort(), [shared, lookup(firstSha), lookup(secondSha)].sort())
    const cards = first.locator('[data-player-id]')
    assert.deepEqual(await cards.locator('[data-card-label]').allTextContents(), ['Alexandria Montgomery', 'Kai'])
    const portraits = cards.locator('img')
    assert.equal(await portraits.count(), 2)
    await portraits.evaluateAll(images => Promise.all(images.map(image => image.decode())))
    assert.deepEqual(await portraits.evaluateAll(images => images.map(img => new URL(img.src).hostname)),
        ['www.gravatar.com', 'avatars.githubusercontent.com'])
    await cards.first().evaluate(async card => {
        const overlay = new Image()
        overlay.src = getComputedStyle(card).backgroundImage.slice(5, -2)
        await overlay.decode()
    })
    await denied.locator('img').waitFor({state: 'detached'})
    assert.equal(await denied.innerText(), 'Lee')
    const blocked = await denied.evaluate(() => window.blockedPortraits)
    assert.ok(blocked.some(url => url.startsWith('https://www.gravatar.com')),
        'the other panel must not inherit image approval through the shared roster')
    const portraitWidths = () => portraits.evaluateAll(images => images.map(image => image.offsetWidth))
    assert.deepEqual(await portraitWidths(), [30, 30])
    await assertCardRow(cards)
    const dimensions = await cards.evaluateAll(elements => elements.map(card => [card.offsetWidth, card.offsetHeight]))
    assert.deepEqual(dimensions[0], dimensions[1])
    const panel = page.locator('#panel-build')
    const credits = panel.getByRole('button', {name: /Head commit/})
    assert.equal(await credits.count(), 1)
    assert.match(await credits.innerText(), /Passed/)
    const status = await credits.boundingBox()
    const frame = await panel.locator('iframe').boundingBox()
    assert.ok(frame.x >= status.x + status.width, 'the contributor widget belongs beside the build status')
    assert.ok(frame.y < status.y + status.height, 'the widget frame starts in the status row')
    await capture(panel, 'after-1280')
    await capture(page.locator('#panel-release'), 'denied-1280')
    const forCommit = (request, hash) =>
        request.url().endsWith('/api/widget/team/build') && request.postData()?.includes(hash)
    const pending = page.waitForRequest(request => forCommit(request, next))
    service.sha = next
    await page.clock.fastForward(3000)
    const old = await pending
    const aborted = page.waitForEvent('requestfailed', request => request === old)
    const fallbackRequest = page.waitForResponse(response => forCommit(response.request(), missing))
    service.sha = missing
    await page.clock.fastForward(3000)
    await Promise.all([aborted, fallbackRequest])
    await page.locator('#panel-build').getByText('Shared waiting').waitFor()
    delayed.resolve()
    playerList = roster.map(player => player.id === 'p1' ? {...player, name: 'Leona'} : player)
    await page.clock.fastForward(30000)
    await second.getByText('Leona').waitFor()
    await first.locator('[data-player-id="p0"]').waitFor()
    assert.deepEqual(await cards.locator('[data-card-label]').allTextContents(), ['Ada'])
    await first.getByText('Author', {exact: true}).waitFor()
    await first.getByText('Co-author', {exact: true}).waitFor()
    await first.getByRole('listitem', {name: 'Co-author, Lee'}).waitFor()
    assert.deepEqual(calls.slice(3), [lookup(next), lookup(missing), shared])
    assert.deepEqual(await portraitWidths(), [30])
    await capture(page.locator('#panel-build'), 'fallback')
    await page.setViewportSize(viewports[1])
    await capture(page.locator('#panel-build'), 'after-390')
})

test('a names-only transfer keeps reported credits when the roster is denied', async () => {
    await using resources = new AsyncDisposableStack()
    const calls = []
    const page = await buildBoard(resources, true, {
        sha: firstSha,
        namesOnly: true,
        position: wide,
        query({operationName}) {
            calls.push(operationName)
            return new Response(null, {status: 403})
        },
    })
    const panel = page.locator('#panel-build')
    const frame = panel.frameLocator('iframe')
    await panel.getByText(/failed/i).waitFor()
    await frame.getByRole('listitem', {name: 'Author, Ada'}).waitFor()
    await frame.getByRole('listitem', {name: 'Co-author, Lee'}).waitFor()
    assert.deepEqual(calls, ['DashboardRoster'])
    assert.equal(await frame.locator('[data-player-id]').count(), 0)
})

test('a compact build fits two cards above GitHub checks and keeps reported names when space runs out', async () => {
    await using resources = new AsyncDisposableStack()
    const page = await buildBoard(resources, true, {
        sha: firstSha,
        position: {x: 0, y: 0, w: 2, h: 4},
        checks: ['Gradle', 'Deploy Dashboard'],
        query({operationName}) {
            const contributors = [{playerId: 'p2'}, {playerId: 'p3'}]
            const party = operationName === 'DashboardRoster' ? {playerList: roster} : {contributionReportByHash: {contributors}}
            return Response.json({data: {party}})
        },
    })
    const panel = page.locator('#panel-build')
    const status = panel.getByRole('button', {name: /Passed · Head commit · Author Ada/})
    const frame = panel.frameLocator('iframe')
    const cards = frame.locator('[data-player-id]')
    await frame.getByRole('listitem', {name: 'Contributor, Kai'}).waitFor()
    await assertCardRow(cards)
    const button = await status.boundingBox()
    const slot = await panel.locator('iframe').boundingBox()
    assert.ok(slot.x >= button.x + button.width && slot.y < button.y + button.height)
    const report = panel.getByRole('region', {name: 'GitHub checks'})
    const first = report.getByText(/Gradle · success/)
    const second = report.getByText(/Deploy Dashboard · success/)
    const visibleInReport = async check => {
        const area = await report.boundingBox()
        const result = await check.boundingBox()
        return result.y >= area.y && result.y + result.height <= area.y + area.height
    }
    assert.ok(await visibleInReport(first))
    await capture(panel, 'compact-1280')
    await report.locator('summary').first().press('Tab')
    assert.ok(await visibleInReport(second))
    await page.setViewportSize({width: 1280, height: 420})
    await panel.locator('iframe').waitFor({state: 'detached'})
    await capture(panel, 'compact-short')
    await status.press('Enter')
    await panel.getByText('Co-authors Lee', {exact: true}).waitFor()
})

test('the packaged example fits both fallback cards and both checks without scrolling', async () => {
    const [example] = parse(artifact('board.yaml')).boards.team.panels
    assert.deepEqual(example.position, {x: 0, y: 0, w: 2, h: 5})
    assert.equal(example.density, 'compact')
    await using resources = new AsyncDisposableStack()
    const page = await buildBoard(resources, true, {
        sha: firstSha,
        checks: ['Gradle', 'Deploy Dashboard'],
        query({operationName}) {
            const party = operationName === 'DashboardRoster' ? {playerList: roster} : {contributionReportByHash: null}
            return Response.json({data: {party}})
        },
    })
    const panel = page.locator('#panel-build')
    const frame = panel.frameLocator('iframe')
    await frame.getByRole('listitem', {name: 'Author, Ada'}).locator('img').waitFor()
    await frame.getByRole('listitem', {name: 'Co-author, Lee'}).locator('img').waitFor()
    await assertCardRow(frame.locator('[data-player-id]'))
    const report = panel.getByRole('region', {name: 'GitHub checks'})
    await report.getByText(/Deploy Dashboard · success/).waitFor()
    assert.ok(await report.evaluate(node => node.scrollHeight <= node.clientHeight))
    const label = panel.getByText(example.detail_widget.label, {exact: true}).filter({visible: true})
    assert.ok(await label.evaluate(node => node.scrollWidth <= node.clientWidth), 'widget label fits the compact footer')
    await capture(panel, 'compact-fallback')
})

async function assertCardRow(cards) {
    await cards.locator('img').evaluateAll(images => Promise.all(images.map(image => image.decode())))
    const bounds = await cards.evaluateAll(elements => elements.map(card => {
        const {top, bottom, left, right} = card.getBoundingClientRect()
        const matrix = new DOMMatrix(getComputedStyle(card).transform)
        const angle = Math.round(Math.atan2(matrix.b, matrix.a) * 180 / Math.PI)
        return {top, left, right, angle, fits: top >= 0 && left >= 0 && bottom <= innerHeight && right <= innerWidth}
    }))
    assert.equal(bounds.length, 2)
    assert.ok(bounds.every(card => card.fits), JSON.stringify(bounds))
    assert.equal(bounds[0].top, bounds[1].top)
    assert.deepEqual(bounds.map(card => card.angle), [-8, 8])
    assert.ok(Math.abs(bounds[1].left - bounds[0].right) < 3, 'tilted cards sit edge to edge')
}
