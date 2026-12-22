# Current Pairs on ze-great-team

All authenticated viewers on
the approved Auth0 audience can submit arbitrary GraphQL queries with an
enabled credential, including queries for emails and history. The party ID
is a request label. Only the dedicated read-only Party Secret limits access.
Review membership, the [publisher policy](../../client/widget/security.txt)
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

Review [the proposed approval](current-pairs-grant.json). Setting
`trustFutureReleases` to true trusts everyone who can publish Coupling
production code or change the master deployment job with the entire API
response. The job runs repository code. Keep exact approval if those
contributors should not have this authority. A page check verifies one
download. The publisher still controls subsequent browser navigation.

Run **Update AWS infrastructure** with **Dashboard infrastructure** on
master. Review the GitHub OIDC stack update. It publishes the approval as
`CurrentPairsGrant` and grants the deployment role only
`secretsmanager:DescribeSecret` for this secret. The statement ID includes
the approval digest. Approve and wait for bootstrap verification, then
rerun **Deploy Dashboard** on the successful master build containing this
workflow. No GitHub variable is needed.

### Follow client releases

The successful master build sends its client version and manifest digest
to **Deploy Dashboard** as `CURRENT_PAIRS_RELEASE`. When the deployed
approval opts in, `prepareDashboardBoard` verifies that release's manifest,
production HTML, security statement and shared scripts. It writes a copy
of the team board under `build/dashboard/board.yaml`. Packaging uses that
copy. Composition checks the approved viewer fingerprint, endpoint, party,
publisher, credential and statement pin before issuing an exact grant.
A mismatch stops deployment. The bearer stays separate.

Keep [board.yaml](board.yaml) as the manual baseline. Existing exact
approvals still use it. To resume manual approval, pin the desired
manifest and integrity there, replace the follow policy with the matching
single grant object from the published grants.json with the approved
party substituted, then approve the infrastructure update and redeploy.
For a changed security statement, review the new disclosure and update
`policyPin` through the same administrator workflow.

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
AWS access, set `CURRENT_PAIRS_RELEASE` to the successful build's
`version:sha256-base64digest` when following releases. Run
`./gradlew :deploy:dashboard:composeDashboard` to prepare the template
under `build/composed` without uploading it.

## Withdraw or recover

To roll back, rerun **Deploy Dashboard** on the earlier successful
follow-enabled build after reviewing that revision of the entire board
and deployment code. This rechecks its immutable files against the current
approval. If the job outputs are unavailable or policy has changed, use
manual approval above. Avoid overlapping deployment runs.

Revoke the Party Secret in Coupling immediately to stop further reads.
To withdraw approval, set [the grant](current-pairs-grant.json) to JSON
`null`, apply the reviewed admin update and redeploy Dashboard. Reload
boards to clear previous results. To restore the prior board as well,
revert the board change in 37fb9cdc4 through the normal release process.

For rotation, replace the secret value with a fresh read-only credential
under `coupling` and redeploy Dashboard. The new version ID changes the
function configuration. Restore withdrawn approval via admin review first.
