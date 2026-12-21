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

For first setup, the owner runs this in AWS CloudShell with the default
Secrets Manager key. It creates a billable secret and grants the stack
execution role read access to that ARN. It prints only the nonsecret
operator configuration. Stop if the secret or policy already exists.

```bash
python3 - <<'PY'
import boto3, getpass, json
session = boto3.Session(region_name="us-east-1")
assert session.client("sts").get_caller_identity()["Account"] == "174159267544"
iam = session.client("iam")
role = "ze-great-team-dashboard-execution"
policy = "ReadCurrentPairs"
assert policy not in iam.list_role_policies(RoleName=role)["PolicyNames"]
token = getpass.getpass("Dedicated read-only Party Secret: ")
assert token and token == token.strip()
arn = session.client("secretsmanager").create_secret(
    Name="ze-great-team-dashboard/current-pairs",
    SecretString=json.dumps({"coupling": token})
)["ARN"]
iam.put_role_policy(RoleName=role, PolicyName=policy, PolicyDocument=json.dumps({
    "Version": "2012-10-17",
    "Statement": [{"Effect": "Allow", "Action": "secretsmanager:GetSecretValue", "Resource": arn}]
}))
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
After withdrawal the owner can remove the added permission in CloudShell.

```bash
aws iam delete-role-policy --role-name ze-great-team-dashboard-execution --policy-name ReadCurrentPairs
```

For recovery with the same secret ARN, replace its JSON value with a fresh
read-only credential, restore the scoped permission and re-enable the
reviewed variable after a successful ungranted deployment. Changing only
the secret value does not force CloudFormation to update the function.
