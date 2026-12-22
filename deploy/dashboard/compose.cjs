const {readFileSync, writeFileSync} = require('node:fs')
const {join} = require('node:path')
const {currentPairs, origin, pin, releasePage, stackOutputs} = require('./release.cjs')
const {isDeepStrictEqual} = require('node:util')
const {parse, parseDocument} = require('yaml')

function deployedSettings(core, adapter, describe) {
    if (adapter.CurrentPairsGrant === undefined) return undefined
    const grant = JSON.parse(adapter.CurrentPairsGrant)
    const secretArn = core.CurrentPairsSecretArn
    if (typeof secretArn !== 'string' ||
        !/^arn:aws:secretsmanager:us-east-1:174159267544:secret:ze-great-team-dashboard\/current-pairs-[a-zA-Z0-9]{6}$/.test(secretArn)) {
        throw new Error('Expected the dedicated Current Pairs secret ARN')
    }
    const metadata = describe(secretArn)
    if (metadata.DeletedDate) return {grant}
    const version = Object.keys(metadata.VersionIdsToStages ?? {})
        .find(id => metadata.VersionIdsToStages[id].includes('AWSCURRENT'))
    return version ? {grant, secretArn, version} : {grant}
}

function describeSecret(arn) {
    return JSON.parse(require('node:child_process').execFileSync('aws', [
        'secretsmanager', 'describe-secret', '--secret-id', arn, '--region', 'us-east-1', '--output', 'json', '--no-cli-pager',
    ]))
}

function compose(template, boardText, settings, selection, viewerPolicy) {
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
    const {endpoint, resource, integrity, manifest} = currentPairs(board)
    const {widget} = JSON.parse(manifest)
    const {grant: approval, secretArn, version} = settings
    const scope = {endpoint, resource, credential: 'coupling', page_origin: origin}
    const grant = {endpoint, resource, integrity, credential: scope.credential, page_origin: origin}
    const expected = approval.trustFutureReleases === true
        ? {...scope, trustFutureReleases: true, viewerPolicy, policyPin: releasePage(manifest, selection).security_policy.integrity}
        : grant
    if (endpoint !== origin + '/api/graphql' || widget.mode !== 'page' || new URL(widget.url).origin !== origin ||
        integrity !== pin(manifest) || !isDeepStrictEqual(approval, expected)) {
        throw new Error('Current Pairs grant does not match the production board')
    }
    variables.set('WIDGET_GRANTS', JSON.stringify([grant]))
    if (version) {
        variables.set('WIDGET_BEARERS', '{{resolve:secretsmanager:' + secretArn + ':SecretString:::' + version + '}}')
    }
    return document.toString({lineWidth: 0})
}

module.exports = {compose, deployedSettings}

if (require.main === module) {
    const [release, output, core, adapter, board, selection] = process.argv.slice(2)
    const handoff = JSON.parse(readFileSync(join(release, 'deployment.json'), 'utf8'))
    const deploy = handoff.commands.deploy
    const index = deploy.indexOf('--template-file')
    if (index < 0 || deploy[index + 1] !== join(release, handoff.template)) {
        throw new Error('Unexpected Dashboard deployment template path')
    }
    const parameters = JSON.parse(readFileSync(join(release, 'parameters.json'), 'utf8'))
    const viewerPolicy = parameters.find(p => p.ParameterKey === 'ApprovedViewerPolicy')?.ParameterValue
    const template = compose(readFileSync(deploy[index + 1], 'utf8'), readFileSync(board, 'utf8'),
        deployedSettings(stackOutputs(core), stackOutputs(adapter), describeSecret), selection, viewerPolicy)
    deploy[index + 1] = join(output, handoff.template)
    writeFileSync(deploy[index + 1], template)
    writeFileSync(join(output, 'deployment.json'), JSON.stringify(handoff, null, 2))
}
