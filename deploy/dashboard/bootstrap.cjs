const {createHash} = require('node:crypto')
const {readFileSync, writeFileSync} = require('node:fs')
const {parseDocument} = require('yaml')

function bootstrap(source) {
    const template = parseDocument(source)
    if (template.errors.length || template.hasIn(['Resources', 'CurrentPairsSecret'])) {
        throw new Error('Review the core bootstrap before adding Current Pairs')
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
    const [input, output] = process.argv.slice(2)
    const handoff = JSON.parse(readFileSync(input, 'utf8'))
    const command = handoff.awsCommand
    const index = command.indexOf('--template-body')
    if (handoff.kind !== 'core' || index < 0 || !command[index + 1].endsWith('/core-v1.yml')) {
        throw new Error('Unexpected Dashboard core template')
    }
    const source = readFileSync(new URL(command[index + 1]), 'utf8')
    const digest = text => createHash('sha256').update(text).digest('hex')
    if (digest(source) !== handoff.templateSha256) throw new Error('Core template digest mismatch')
    const result = bootstrap(source)
    writeFileSync(output, result)
    handoff.templateSha256 = digest(result)
    command[index + 1] = 'file://' + output
    process.stdout.write(JSON.stringify(handoff))
}
