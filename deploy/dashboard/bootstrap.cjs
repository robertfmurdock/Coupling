const {createHash} = require('node:crypto')
const {readFileSync, writeFileSync} = require('node:fs')
const {parseDocument} = require('yaml')

const digest = text => createHash('sha256').update(text).digest('hex')

function bootstrap(source, kind, approval) {
    const template = parseDocument(source)
    if (template.errors.length || template.hasIn(['Resources', 'CurrentPairsSecret']) || template.hasIn(['Outputs', 'CurrentPairsGrant'])) {
        throw new Error('Review the Dashboard bootstrap before adding Current Pairs')
    }
    if (kind === 'github-oidc') {
        if (approval === null) return source
        const grant = JSON.stringify(approval)
        const policies = template.getIn(['Resources', 'GitHubDeployRole', 'Properties', 'Policies'])
        const policy = policies.items.find(item => item.get('PolicyName') === 'DeployOneDashboard')
        // A grant revision must produce a reviewable resource change, even if only the output differs.
        policy.getIn(['PolicyDocument', 'Statement']).add({
            Sid: 'InspectCurrentPairs' + digest(grant),
            Effect: 'Allow',
            Action: 'secretsmanager:DescribeSecret',
            Resource: 'arn:aws:secretsmanager:us-east-1:174159267544:secret:ze-great-team-dashboard/current-pairs-??????',
        })
        template.setIn(['Outputs', 'CurrentPairsGrant'], {Value: grant})
        return template.toString({lineWidth: 0})
    }
    const policies = template.getIn(['Resources', 'CloudFormationExecutionRole', 'Properties', 'Policies'])
    const policy = policies.items.find(item => item.get('PolicyName') === 'DashboardApplicationResources')
    const secret = parseDocument(`
Type: AWS::SecretsManager::Secret
DeletionPolicy: Retain
UpdateReplacePolicy: Retain
Properties:
  Name: ze-great-team-dashboard/current-pairs
`)
    template.setIn(['Resources', 'CurrentPairsSecret'], secret.contents)
    policy.getIn(['PolicyDocument', 'Statement']).add(parseDocument(`
Sid: ReadCurrentPairs
Effect: Allow
Action: secretsmanager:GetSecretValue
Resource: !Ref CurrentPairsSecret
`).contents)
    template.setIn(['Outputs', 'CurrentPairsSecretArn'], parseDocument('Value: !Ref CurrentPairsSecret').contents)
    return template.toString({lineWidth: 0})
}

module.exports = bootstrap

if (require.main === module) {
    const [input, output, kind] = process.argv.slice(2)
    const handoff = JSON.parse(readFileSync(input, 'utf8'))
    const command = handoff.awsCommand
    const index = command.indexOf('--template-body')
    const filename = kind === 'core' ? '/core-v1.yml' : '/github-oidc-v2.yml'
    if (handoff.kind !== kind || index < 0 || !command[index + 1].endsWith(filename)) {
        throw new Error('Unexpected Dashboard bootstrap template')
    }
    const source = readFileSync(new URL(command[index + 1]), 'utf8')
    if (digest(source) !== handoff.templateSha256) throw new Error('Bootstrap template digest mismatch')
    const approval = kind === 'github-oidc' ? require('./current-pairs-grant.json') : undefined
    const result = bootstrap(source, kind, approval)
    writeFileSync(output, result)
    handoff.templateSha256 = digest(result)
    command[index + 1] = 'file://' + output
    process.stdout.write(JSON.stringify(handoff))
}
