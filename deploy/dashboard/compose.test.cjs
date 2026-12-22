const {compose, deployedSettings} = require('./compose.cjs')
const {test} = require('node:test')
const assert = require('node:assert/strict')
const {readFileSync} = require('node:fs')
const {parse, parseDocument} = require('yaml')
const bootstrap = require('./bootstrap.cjs')

const release = process.argv[2]
const board = readFileSync(__dirname + '/board.yaml', 'utf8')
const template = readFileSync(release + '/template.yml', 'utf8')
const approval = require('./current-pairs-grant.json')
const {endpoint, resource, integrity, manifest} = parse(board).boards['ze-great-team'].panels.find(p => p.id === 'current-pairs').request_widget
const grant = {endpoint, resource, integrity, credential: 'coupling', page_origin: 'https://coupling.zegreatrob.com'}
const secretArn = 'arn:aws:secretsmanager:us-east-1:174159267544:secret:ze-great-team-dashboard/current-pairs-abc123'
const settings = {grant, secretArn, version: 'v2'}
const variables = text => parse(text, {logLevel: 'error'}).Resources.ServerFunction.Properties.Environment.Variables

const {pin, prepareBoard} = require('./release.cjs')
const viewerPolicy = JSON.parse(readFileSync(release + '/parameters.json')).find(p => p.ParameterKey === 'ApprovedViewerPolicy').ParameterValue
const pinnedPage = JSON.parse(manifest).widget
const follow = {
    viewerPolicy,
    endpoint, resource, credential: 'coupling', page_origin: grant.page_origin,
    trustFutureReleases: true,
    policyPin: pinnedPage.security_policy.integrity,
}
const pinnedRelease = new URL(pinnedPage.url).pathname.split('/').at(-2) + ':' + integrity

test('the packaged Lambda keeps source credentials and receives only the approved grant and secret reference', () => {
    const result = compose(template, board, settings)
    const original = variables(template)
    assert.ok(original.SECRET_REFERENCE)
    assert.ok(original.APPROVED_VIEWER_POLICY)
    assert.deepEqual(variables(result), {
        ...original,
        WIDGET_GRANTS: JSON.stringify([grant]),
        WIDGET_BEARERS: '{{resolve:secretsmanager:' + secretArn + ':SecretString:::v2}}',
    })
})

test('withdrawing approval restores the stock template', () => {
    assert.equal(compose(template, board), template)
})

test('rejects mismatched approvals and unrelated secrets before upload', () => {
    for (const key of Object.keys(grant)) {
        assert.throws(() => compose(template, board, {...settings, grant: {...grant, [key]: grant[key] + 'x'}}), /grant/)
    }
    assert.throws(() => deployedSettings({CurrentPairsSecretArn: 'other'}, {CurrentPairsGrant: JSON.stringify(grant)}, assert.fail), /secret ARN/)
    assert.throws(() => compose(template, board.replace('mode: authenticated', 'mode: public'), settings), /audience/)
})

test('an edited manifest cannot reuse the operator approval', () => {
    const edited = board.replace('index.html', 'other.html')
    assert.throws(() => compose(template, edited, settings), /grant/)
})

test('core adds an empty retained secret and scopes the execution role to that secret', () => {
    const source = readFileSync(process.argv[3], 'utf8')
    const result = parseDocument(bootstrap(source, 'core'))
    const resources = result.get('Resources')
    assert.deepEqual(resources.get('CurrentPairsSecret').toJSON(), {
        Type: 'AWS::SecretsManager::Secret',
        DeletionPolicy: 'Retain',
        UpdateReplacePolicy: 'Retain',
        Properties: {Name: 'ze-great-team-dashboard/current-pairs'},
    })
    const policies = resources.getIn(['CloudFormationExecutionRole', 'Properties', 'Policies'])
    const statements = policies.getIn([0, 'PolicyDocument', 'Statement'])
    const read = statements.items.pop()
    assert.deepEqual(read.toJSON(), {
        Sid: 'ReadCurrentPairs',
        Effect: 'Allow',
        Action: 'secretsmanager:GetSecretValue',
        Resource: 'CurrentPairsSecret',
    })
    assert.equal(read.get('Resource', true).tag, '!Ref')
    resources.delete('CurrentPairsSecret')
    assert.equal(result.getIn(['Outputs', 'CurrentPairsSecretArn', 'Value']), 'CurrentPairsSecret')
    result.deleteIn(['Outputs', 'CurrentPairsSecretArn'])
    assert.equal(result.toString(), parseDocument(source).toString())
})

test('the admin adapter publishes the approval and permits only secret metadata reads', () => {
    const source = readFileSync(process.argv[4], 'utf8')
    assert.equal(bootstrap(source, 'github-oidc', null), source)
    if (approval?.trustFutureReleases) {
        assert.deepEqual(approval, {...follow, policyPin: pin(readFileSync(__dirname + '/../../client/widget/security.txt'))})
    } else if (approval !== null) assert.deepEqual(approval, grant)
    const document = parseDocument(bootstrap(source, 'github-oidc', approval ?? grant))
    const result = document.toJS()
    assert.deepEqual(JSON.parse(result.Outputs.CurrentPairsGrant.Value), approval ?? grant)
    const policies = result.Resources.GitHubDeployRole.Properties.Policies
    const permissions = policies.flatMap(p => p.PolicyDocument.Statement)
        .filter(s => String(s.Action).includes('secretsmanager:'))
    assert.equal(permissions.length, 1)
    assert.equal(permissions[0].Action, 'secretsmanager:DescribeSecret')
    assert.equal(permissions[0].Resource, secretArn.slice(0, -6) + '??????')
    document.getIn(['Resources', 'GitHubDeployRole', 'Properties', 'Policies', 0, 'PolicyDocument', 'Statement']).items.pop()
    document.deleteIn(['Outputs', 'CurrentPairsGrant'])
    assert.equal(document.toString(), parseDocument(source).toString())
})

test('an approved page keeps its credentialed grant while no current bearer is available', () => {
    const core = {CurrentPairsSecretArn: secretArn}
    const adapter = {CurrentPairsGrant: JSON.stringify(grant)}
    for (const metadata of [
        {},
        {VersionIdsToStages: {v1: ['AWSPREVIOUS']}},
        {DeletedDate: 'today', VersionIdsToStages: {v1: ['AWSCURRENT']}},
    ]) {
        const deployed = deployedSettings(core, adapter, () => metadata)
        assert.deepEqual(variables(compose(template, board, deployed)), {
            ...variables(template),
            WIDGET_GRANTS: JSON.stringify([grant]),
        })
    }
})

test('only an approved request with a current credential receives the secret reference', () => {
    const core = {CurrentPairsSecretArn: secretArn}
    const adapter = {CurrentPairsGrant: JSON.stringify(grant)}
    const current = arn => {
        assert.equal(arn, secretArn)
        return {VersionIdsToStages: {v1: ['AWSPREVIOUS'], v2: ['AWSCURRENT']}}
    }
    assert.equal(deployedSettings(core, {}, assert.fail), undefined)
    assert.deepEqual(deployedSettings(core, adapter, current), settings)
    const rotated = deployedSettings(core, adapter, () => ({VersionIdsToStages: {v3: ['AWSCURRENT']}}))
    assert.equal(variables(compose(template, board, rotated)).WIDGET_BEARERS,
        '{{resolve:secretsmanager:' + secretArn + ':SecretString:::v3}}')
    assert.throws(() => deployedSettings({}, adapter, assert.fail), /secret ARN/)
})

test('following a release issues only the exact page grant for the selected manifest', () => {
    const approved = {...settings, grant: follow}
    assert.equal(variables(compose(template, board, approved, pinnedRelease, viewerPolicy)).WIDGET_GRANTS, JSON.stringify([grant]))
    for (const key of Object.keys(follow)) {
        const changed = {...follow, [key]: follow[key] + 'x'}
        assert.throws(() => compose(template, board, {...settings, grant: changed}, pinnedRelease, viewerPolicy), /grant/)
    }
    assert.throws(() => compose(template, board, approved), /release/)
    assert.throws(() => compose(template, board, approved, pinnedRelease + 'x'), /release/)
})

function publisher(version) {
    const base = grant.page_origin + '/widgets/current-pairs/' + version + '/'
    const assets = 'https://assets.zegreatrob.com/coupling/'
    const script = assets + 'shared/assets/current-pairs-a123.js'
    const map = {imports: {'current-pairs': script}, integrity: {[script]: pin('render()')}}
    const html = '<script type="importmap">' + JSON.stringify(map) + '</script>'
    const widget = {
        mode: 'page', url: base + 'index.html', integrity: pin(html),
        security_policy: {url: base + 'security.txt', integrity: pin('reviewed')},
    }
    const manifest = JSON.stringify({widget, disclosure: 'full-json'}) + '\n'
    const files = {
        [assets + version + '/widgets/current-pairs/manifest.json']: manifest,
        [widget.url]: html,
        [widget.security_policy.url]: 'reviewed',
        [script]: 'render()',
    }
    const policy = {...follow, policyPin: pin('reviewed')}
    const selection = version + ':' + pin(manifest)
    return {manifest, files, policy, selection, read: url => Buffer.from(files[url])}
}

test('upgrade and rollback preserve the team board and bind the packaged page to each release', async () => {
    let text = board
    for (const version of ['1.2.3', '1.2.4', '1.2.3']) {
        const {manifest, policy, selection, read} = publisher(version)
        text = await prepareBoard(text, policy, selection, read)
        assert.equal(text.split('\n')[0], board.split('\n')[0])
        const expected = parse(board)
        const request = expected.boards['ze-great-team'].panels.find(p => p.id === 'current-pairs').request_widget
        Object.assign(request, {manifest, integrity: pin(manifest)})
        assert.deepEqual(parse(text), expected)
        const result = compose(template, text, {grant: policy}, selection, viewerPolicy)
        assert.deepEqual(JSON.parse(variables(result).WIDGET_GRANTS), [{...grant, integrity: pin(manifest)}])
        assert.equal(variables(result).WIDGET_BEARERS, undefined)
    }
})

test('every published file must match and a policy change needs review', async () => {
    const {files, policy, selection, read} = publisher('1.2.3')
    for (const file of Object.keys(files)) {
        await assert.rejects(prepareBoard(board, policy, selection, url => url === file ? 'changed' : read(url)), /release|integrity/)
    }
    await assert.rejects(prepareBoard(board, follow, selection, read), /security policy/)
    await assert.rejects(prepareBoard(board, policy, selection + 'x', read), /release/)
    await assert.rejects(prepareBoard(board, policy, '../bad', assert.fail), /version/)
    for (const manual of [grant, null]) assert.equal(await prepareBoard(board, manual, selection, assert.fail), board)
})
