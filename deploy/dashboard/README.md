# Current Pairs on ze-great-team

All authenticated viewers on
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

The [access stack](../endpoints/README.md#one-time-owner-setup) and core
secret are already provisioned. Core owns the retained secret, its ARN
output and the execution role’s scoped read permission.

Review [the grant](current-pairs-grant.json) against the
[published release](https://assets.zegreatrob.com/coupling/1.1.1076/widgets/current-pairs/grants.json)
and approved party. Run **Update AWS infrastructure** with **Dashboard
infrastructure** on master. Review the GitHub OIDC stack update. It
publishes the grant as `CurrentPairsGrant` and grants the deployment role
only `secretsmanager:DescribeSecret` for this secret. The statement ID
includes the grant digest so a revised approval appears as a role change.
Approve and wait for bootstrap verification. No GitHub variable is needed.

### Activate in normal deployment

Set the secret in us-east-1 to a JSON object with the single key
`coupling` and the dedicated read-only Party Secret as its value.
For first setup the owner can use this private prompt in CloudShell.

```bash
python3 - <<'PY'
import boto3, getpass, json
session = boto3.Session(region_name="us-east-1")
assert session.client("sts").get_caller_identity()["Account"] == "174159267544"
secrets = session.client("secretsmanager")
secret = secrets.describe_secret(SecretId="ze-great-team-dashboard/current-pairs")
assert not secret.get("VersionIdsToStages")
token = getpass.getpass("Dedicated read-only Party Secret: ")
assert token and token == token.strip()
secrets.put_secret_value(SecretId=secret["ARN"], SecretString=json.dumps({"coupling": token}))
PY
```

Rerun **Deploy Dashboard** on the approved master build. Normal deployment
reads the deployed stack outputs and current version ID. CloudFormation
resolves the credential. Missing approval blocks the publisher page.
With approval and an empty secret, the page loads and shows “Pairs
unavailable”. Dashboard denies the request before contacting Coupling.
An approved grant that disagrees with the board stops upload even when
there is no credential.

Verify a signed-out request is denied and the other panels still work.
After adding the credential and redeploying, verify an approved viewer
sees a saved change within a refresh cycle.

For offline checks use `./gradlew :deploy:dashboard:check`. With read-only
AWS access, `./gradlew :deploy:dashboard:composeDashboard` prepares the same
template used by dry runs and deployment under `build/composed`.

## Withdraw or recover

Revoke the Party Secret in Coupling immediately to stop further reads.
To withdraw approval, set [the grant](current-pairs-grant.json) to JSON
`null`, apply the reviewed admin update and redeploy Dashboard. Reload
boards to clear previous results. To restore the prior board as well,
revert the board change in 37fb9cdc4 through the normal release process.

For rotation, replace the secret value with a fresh read-only credential
under `coupling` and redeploy Dashboard. The new version ID changes the
function configuration. Restore withdrawn approval via admin review first.
