const compose = require('./compose.cjs')
const {test} = require('node:test')
const assert = require('node:assert/strict')
const {readFileSync} = require('node:fs')
const {parse} = require('yaml')

const release = process.argv[2]
const board = readFileSync(__dirname + '/board.yaml', 'utf8')
const template = readFileSync(release + '/template.yml', 'utf8')
const grant = {
    endpoint: 'https://coupling.zegreatrob.com/api/graphql',
    resource: '9df8b8ef-f10f-4b75-bde1-d691c148378c',
    integrity: 'sha256-r68zLs3ZqghpRTfrxa2tWoAvWo1xOf9tE7a7nhPhJcA=',
    credential: 'coupling',
    page_origin: 'https://coupling.zegreatrob.com',
}
const secretArn = 'arn:aws:secretsmanager:us-east-1:174159267544:secret:ze-great-team-dashboard/current-pairs-abc123'
const settings = {grant, secretArn}
const variables = text => parse(text, {logLevel: 'error'}).Resources.ServerFunction.Properties.Environment.Variables

test('the packaged Lambda keeps source credentials and receives only the approved grant and secret reference', () => {
    const result = compose(template, board, settings)
    const original = variables(template)
    assert.ok(original.SECRET_REFERENCE)
    assert.ok(original.APPROVED_VIEWER_POLICY)
    assert.deepEqual(variables(result), {
        ...original,
        WIDGET_GRANTS: JSON.stringify([grant]),
        WIDGET_BEARERS: '{{resolve:secretsmanager:' + secretArn + ':SecretString}}',
    })
})

test('withdrawing approval restores the stock template', () => {
    assert.equal(compose(template, board), template)
})

test('rejects mismatched approvals and unrelated secrets before upload', () => {
    for (const key of Object.keys(grant)) {
        assert.throws(() => compose(template, board, {...settings, grant: {...grant, [key]: grant[key] + 'x'}}), /grant/)
    }
    assert.throws(() => compose(template, board, {...settings, secretArn: 'other'}), /secret/)
    assert.throws(() => compose(template, board.replace('mode: authenticated', 'mode: public'), settings), /audience/)
})

test('an edited manifest cannot reuse the operator approval', () => {
    const edited = board.replace('index.html', 'other.html')
    assert.throws(() => compose(template, edited, settings), /grant/)
})

test('core adds an empty retained secret and scopes the execution role to that secret', () => {
    const bootstrap = require('./bootstrap.cjs')
    const {parseDocument} = require('yaml')
    const source = readFileSync(process.argv[3], 'utf8')
    const result = parseDocument(bootstrap(source))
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
