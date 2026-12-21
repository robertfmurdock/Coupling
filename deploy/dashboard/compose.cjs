const {readFileSync, writeFileSync} = require('node:fs')
const {join} = require('node:path')
const {createHash} = require('node:crypto')
const {isDeepStrictEqual} = require('node:util')
const {parse, parseDocument} = require('yaml')

function operatorSettings(value) {
    if (!value) return undefined
    try {
        return JSON.parse(value)
    } catch {
        throw new Error('Invalid DASHBOARD_CURRENT_PAIRS JSON')
    }
}

function compose(template, boardText, settings) {
    const document = parseDocument(template)
    if (document.errors.length) throw new Error('Invalid Dashboard template')
    const variables = document.getIn(['Resources', 'ServerFunction', 'Properties', 'Environment', 'Variables'])
    if (!variables || variables.has('WIDGET_GRANTS') || variables.has('WIDGET_BEARERS')) {
        throw new Error('Review the packaged Dashboard environment before adding widget settings')
    }
    if (settings === undefined) return template

    const board = parse(boardText)
    if (board.auth?.authorization?.mode !== 'authenticated' || board.security !== 'required') {
        throw new Error('Review the Dashboard audience before enabling Current Pairs')
    }
    const panels = Object.values(board.boards).flatMap(board => board.panels.filter(panel => panel.request_widget))
    const [panel] = panels
    if (panels.length !== 1 || panel.id !== 'current-pairs' || panel.type !== 'widget-request') {
        throw new Error('Expected only the Current Pairs request widget')
    }
    const {endpoint, resource, integrity, manifest} = panel.request_widget
    const origin = 'https://coupling.zegreatrob.com'
    const {widget} = JSON.parse(manifest)
    const {grant, secretArn} = settings
    if (endpoint !== origin + '/api/graphql' || widget.mode !== 'page' || new URL(widget.url).origin !== origin ||
        integrity !== 'sha256-' + createHash('sha256').update(manifest).digest('base64') ||
        !isDeepStrictEqual(grant, {endpoint, resource, integrity, credential: 'coupling', page_origin: origin})) {
        throw new Error('Current Pairs grant does not match the production board')
    }
    if (typeof secretArn !== 'string' ||
        !/^arn:aws:secretsmanager:us-east-1:174159267544:secret:ze-great-team-dashboard\/current-pairs-[a-zA-Z0-9]{6}$/.test(secretArn)) {
        throw new Error('Expected the dedicated Current Pairs secret ARN')
    }
    variables.set('WIDGET_GRANTS', JSON.stringify([grant]))
    variables.set('WIDGET_BEARERS', '{{resolve:secretsmanager:' + secretArn + ':SecretString}}')
    return document.toString({lineWidth: 0})
}

module.exports = compose

if (require.main === module) {
    const [release, output] = process.argv.slice(2)
    const handoff = JSON.parse(readFileSync(join(release, 'deployment.json'), 'utf8'))
    const deploy = handoff.commands.deploy
    const index = deploy.indexOf('--template-file')
    if (index < 0 || deploy[index + 1] !== join(release, handoff.template)) {
        throw new Error('Unexpected Dashboard deployment template path')
    }
    const template = compose(readFileSync(deploy[index + 1], 'utf8'), readFileSync(join(__dirname, 'board.yaml'), 'utf8'),
        operatorSettings(process.env.DASHBOARD_CURRENT_PAIRS))
    deploy[index + 1] = join(output, handoff.template)
    writeFileSync(deploy[index + 1], template)
    writeFileSync(join(output, 'deployment.json'), JSON.stringify(handoff, null, 2))
}
