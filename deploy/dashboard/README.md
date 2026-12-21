# Current Pairs on ze-great-team

The default deployment has no widget grant. All authenticated viewers on
the approved Auth0 audience can submit arbitrary GraphQL queries with an
enabled credential, including queries for emails and history. The party ID
is a request label. Only the dedicated read-only Party Secret limits access.
Review membership, the [publisher policy](https://coupling.zegreatrob.com/widgets/current-pairs/1.1.1076/security.txt)
and the [package](../../client/widget/README.md) before enabling it.

## Operator setup

Use a dedicated read-only Party Secret for party
`9df8b8ef-f10f-4b75-bde1-d691c148378c`. Keep it out of chat, GitHub,
Git, command arguments and logs. Review who can read the decrypted Lambda
configuration. [CloudFormation resolves the reference](https://docs.aws.amazon.com/AWSCloudFormation/latest/UserGuide/dynamic-references-secretsmanager.html)
into the Lambda environment. Check the 4 KB total environment budget.
The existing GitHub SSM reference stays separate.

### Admin setup

Use the existing [infrastructure access stack](../endpoints/README.md#one-time-owner-setup).
Once the reviewed revision is on master, the owner updates its workflow
permissions from a fresh CloudShell directory.

```bash
git clone --depth 1 --branch master https://github.com/robertfmurdock/Coupling.git
cd Coupling
git rev-parse HEAD
cat deploy/endpoints/access.yaml
```

Confirm the revision and account, then apply the reviewed policy.

```bash
test "$(aws sts get-caller-identity --query Account --output text)" = 174159267544 &&
  aws cloudformation deploy --region us-east-1 --stack-name coupling-infrastructure-access \
    --template-file deploy/endpoints/access.yaml --capabilities CAPABILITY_NAMED_IAM
```

Run **Update AWS infrastructure** with **Dashboard infrastructure** on
master. Review the core change set for one empty, billable Secrets Manager
secret, a read grant to the application stack execution role and an ARN
output. Reject unrelated changes. Approve and wait for the bootstrap
check. The retained secret survives stack removal. If rollback leaves an
orphan, inspect it before retrying. Never overwrite an existing credential.

### Activate in normal deployment

The owner runs this once in CloudShell after bootstrap. It reads the ARN
from the existing stack, prompts privately for the Party Secret and prints
only the nonsecret operator configuration. Use a fresh read-only credential
and verify the party before entry.

```bash
python3 - <<'PY'
import boto3, getpass, json
session = boto3.Session(region_name="us-east-1")
assert session.client("sts").get_caller_identity()["Account"] == "174159267544"
stack = session.client("cloudformation").describe_stacks(
    StackName="ze-great-team-dashboard-bootstrap"
)["Stacks"][0]
arn = next(o["OutputValue"] for o in stack["Outputs"] if o["OutputKey"] == "CurrentPairsSecretArn")
assert arn.startswith("arn:aws:secretsmanager:us-east-1:174159267544:secret:ze-great-team-dashboard/current-pairs-")
secrets = session.client("secretsmanager")
assert not secrets.describe_secret(SecretId=arn).get("VersionIdsToStages")
token = getpass.getpass("Dedicated read-only Party Secret: ")
assert token and token == token.strip()
secrets.put_secret_value(SecretId=arn, SecretString=json.dumps({"coupling": token}))
print(json.dumps({"secretArn": arn, "grant": {
    "endpoint": "https://coupling.zegreatrob.com/api/graphql",
    "resource": "9df8b8ef-f10f-4b75-bde1-d691c148378c",
    "integrity": "sha256-r68zLs3ZqghpRTfrxa2tWoAvWo1xOf9tE7a7nhPhJcA=",
    "credential": "coupling",
    "page_origin": "https://coupling.zegreatrob.com"
}}))
PY
```

Compare the output with the independently reviewed
[release grant](https://assets.zegreatrob.com/coupling/1.1.1076/widgets/current-pairs/grants.json)
after substituting the approved party. Set the output as the GitHub
`dashboard-production` environment **variable** `DASHBOARD_CURRENT_PAIRS`.
Never include the bearer. Recheck all five fields for upgrades.

With that variable exported locally, run
`./gradlew :deploy:dashboard:check`. Compare
`deploy/dashboard/build/{release,composed}/template.yml`. Only
`WIDGET_GRANTS` and the `WIDGET_BEARERS` reference should be added.
With the variable unset the files must match. Both deployment and
`-PdashboardDryRun=true` use the composed template. The ZIP stays unchanged.

The owner can rerun the Deploy Dashboard job on the approved master build
after setting the variable. Check a signed-out request is denied and an
approved viewer sees Current Pairs update within a refresh cycle after a
saved change. Check the GitHub panels and layout warnings.

## Withdraw or recover

Revoke the Party Secret in Coupling immediately to stop further reads.
Remove the environment variable and redeploy the same revision. Reload
boards to clear previous results. To restore the prior board as well,
revert the board change in 37fb9cdc4 through the normal release process.

For recovery, replace the secret JSON value in Secrets Manager with a fresh
read-only credential under the key `coupling`. Restore the reviewed variable
after a successful ungranted deployment. Changing only the secret value
does not force CloudFormation to update the function.
