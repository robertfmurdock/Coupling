const {createHash} = require('node:crypto')
const {readFileSync, writeFileSync} = require('node:fs')
const {parse, stringify} = require('yaml')

const origin = 'https://coupling.zegreatrob.com'
const assets = 'https://assets.zegreatrob.com/coupling/'
const scripts = assets + 'shared/assets/'
const pin = bytes => 'sha256-' + createHash('sha256').update(bytes).digest('base64')

function stackOutputs(file) {
    const [stack] = JSON.parse(readFileSync(file, 'utf8')).Stacks
    return Object.fromEntries(stack.Outputs.map(({OutputKey, OutputValue}) => [OutputKey, OutputValue]))
}

function currentPairs(board) {
    const panels = Object.values(board.boards).flatMap(board => board.panels.filter(panel => panel.request_widget))
    const [panel] = panels
    if (panels.length !== 1 || panel.id !== 'current-pairs' || panel.type !== 'widget-request') {
        throw new Error('Expected only the Current Pairs request widget')
    }
    return panel.request_widget
}

function releaseVersion(selection) {
    const version = selection?.split(':')[0]
    if (!/^\d+\.\d+\.\d+$/.test(version)) throw new Error('Invalid Current Pairs release version')
    return version
}

function releasePage(manifest, selection) {
    const version = releaseVersion(selection)
    if (selection !== version + ':' + pin(manifest)) throw new Error('Current Pairs release digest mismatch')
    const base = origin + '/widgets/current-pairs/' + version + '/'
    const {widget, disclosure} = JSON.parse(manifest)
    if (disclosure !== 'full-json' || widget.mode !== 'page' || widget.url !== base + 'index.html' ||
        widget.security_policy.url !== base + 'security.txt') {
        throw new Error('Unexpected Current Pairs release')
    }
    return widget
}

async function download(url) {
    const response = await fetch(url, {redirect: 'error', signal: AbortSignal.timeout(30000)})
    if (!response.ok) throw new Error('Could not read ' + url + ': ' + response.status)
    return Buffer.from(await response.arrayBuffer())
}

async function prepareBoard(text, approval, selection, read = download) {
    if (approval?.trustFutureReleases !== true) return text
    const version = releaseVersion(selection)
    const manifest = (await read(assets + version + '/widgets/current-pairs/manifest.json')).toString()
    const page = releasePage(manifest, selection)
    if (page.security_policy.integrity !== approval.policyPin) throw new Error('Review the new Current Pairs security policy')
    async function verify({url, integrity}) {
        const bytes = await read(url)
        if (pin(bytes) !== integrity) throw new Error('Current Pairs integrity mismatch for ' + url)
        return bytes
    }
    await verify(page.security_policy)
    const html = (await verify(page)).toString()
    const [, map] = html.match(/<script type="importmap">(.+?)<\/script>/) ?? []
    const {imports, integrity} = JSON.parse(map)
    if (!imports['current-pairs'] || Object.values(imports).some(url => !Object.hasOwn(integrity, url))) {
        throw new Error('Missing Current Pairs import pin')
    }
    await Promise.all(Object.entries(integrity).map(([url, integrity]) => {
        if (!url.startsWith(scripts) || !/^[\w.-]+\.js$/.test(url.slice(scripts.length))) {
            throw new Error('Unexpected Current Pairs script URL')
        }
        return verify({url, integrity})
    }))
    const board = parse(text)
    Object.assign(currentPairs(board), {manifest, integrity: pin(manifest)})
    const modeline = text.split('\n', 1)[0]
    return modeline + '\n' + stringify(board, {lineWidth: 0})
}

module.exports = {currentPairs, origin, pin, prepareBoard, releasePage, stackOutputs}

if (require.main === module) {
    const [source, output, adapter, selection] = process.argv.slice(2)
    const approval = JSON.parse(stackOutputs(adapter).CurrentPairsGrant ?? 'null')
    prepareBoard(readFileSync(source, 'utf8'), approval, selection).then(text => writeFileSync(output, text))
}
