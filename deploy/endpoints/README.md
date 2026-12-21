# Public endpoint ownership

## 2026-12-21 baseline

In us-east-1, each `coupling-server-<stage>` stack owns the two API IDs
below (`ApiGatewayRestApi` and `WebsocketsApi`) and their stages. The
maintainer manages five public resources per stage separately.
Each `coupling-endpoints-<stage>` stack owns two regional domains,
their root mappings and the socket distribution. All three stages have
been imported. Keep DNS, ACM validation records, shared assets and www
under their existing owners.

Names below omit `.zegreatrob.com`. Regional targets and socket API origins
omit `.execute-api.us-east-1.amazonaws.com`. CloudFront targets omit
`.cloudfront.net`. Certificates are ACM ID prefixes after CPL-119.

| REST host | DNS CNAME | Root API / stage | Mapping ID | Certificate |
| --- | --- | --- | --- | --- |
| sandbox.coupling | d-8z9b8ikg4m | 4vz4c457ji / sandbox | wd4vig | 75becb5e |
| prerelease.coupling | d-u3gnnp3x8b | himnv4xhq6 / prerelease | y8ivun | 75becb5e |
| coupling | d-qebrdrx42k | lgo7x7sx96 / prod | i898o6 | 0a3dbf96 |

Browsers, SDK and CLI use these regional names via the public hosts.
Preserve each public URL including Slack's `/integration/slack/callback`
and `/api/integration/slack/command`. Keep the regional PQ policy and
the default REST endpoints disabled. Recover by restoring the same stage
mapping. Provider registrations require independent verification.

| Socket host | DNS CNAME / distribution | Origin API / stage | Regional target / root mapping | Viewer and regional certificate |
| --- | --- | --- | --- | --- |
| socket.sandbox.coupling | d2onhi4jg1q2ge / E155H72X8X1574 | 0utgt7xzyi / sandbox | d-dhx7ggoimc / 1hcw5l | 2d9cefab |
| socket.prerelease.coupling | d100ejpwalicop / EKLH7265XI24V | 6rsh3iowef / prerelease | d-1chrgfmxk7 / 94p9zs | 82b60dc5 |
| socket.coupling | d1zt7ygcxjuzx8 / E2FH0YT088QSVC | lv62oozfvf / prod | d-fgetvwq4p1 / ftg02i | 75becb5e |

Keep both hops for live updates. All three distributions connect to the
default API hostname over HTTPS with an empty origin path. The browser's
socket host survives through [AllViewer](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/using-managed-origin-request-policies.html).
No edge function adds a stage. Sandbox has only the named sandbox stage
and the smoke connects at `/`. The root mapping explains stage selection.
Treat it as live even though no origin request was captured. Restore the
viewer host, policy and mapping together. No independent DNS failover
was established.

`assets` points to d2gsvk4j16ls8r (E3B4H38HNI9I4H, 0a3dbf96) with
origin `assets.zegreatrob.com.s3.amazonaws.com` and access control
E15XVLD6AI1PBE. The bucket listing showed only `coupling/` and
`coupling-cli/` and no root files. External consumers of those URLs
remain unknown. Preserve versioned downloads, shared browser assets and
old release keys for rollback. Leave this distribution outside stage stacks.

## Cost decision

November 1–30, 2026 UTC, the last full billing month. Cost Explorer
unblended USD by service and usage type covers the whole account.
CloudWatch AWS/CloudFront sums by distribution in Global cover only the
specified viewers. The window predates December's routing work and may
understate current sockets. Missing samples do not establish inactivity.

| Distribution | Requests | Download bytes | Upload bytes |
| --- | ---: | ---: | ---: |
| Sandbox socket | 38 | 10,162 | 46,226 |
| Prerelease socket | missing | missing | missing |
| Production socket | 43 | 12,960 | 57,493 |
| Assets | 47,808 | 3,359,691,112 | 8,717 |

CloudFront charged $0 for requests and viewer transfer and $0.00000304
for transfer toward origins. API Gateway charged $0.488146 for HTTP,
$0.013321 for REST, $0.000098 for messages and $0.00003625 for connection
minutes. Do not attribute unrelated APIs to Coupling. S3 cost $3.50,
including $3.28 for standard and reduced redundancy storage in us-east-1.
Transfer to CloudFront showed $0. No bucket hit rate or per-route bill
was established.

| Priority | Option | Estimated monthly net at November rates | Removed | Effort and risk |
| --- | --- | --- | ---: | --- |
| 1 | Keep routing and import in place | $0 | 0 | Moderate review, preserves URLs and recovery |
| 2 | Reduce asset cache variants | At most $0.01390 gross across all 34,741 us-east-1 S3 Tier 2 requests, actual net unknown | 0 | Low upside, cross-origin correctness risk |
| 3 | Remove socket domains and mappings | No observed fixed charge to save | 6 | Requires changing forwarded host and stage path, high outage risk |
| 4 | Use regional sockets directly | Under $0.000004 gross before any regional transfer cost, messages and minutes remain | 3 | DNS migration, loss of demonstrated hybrid viewer path |

Keep the current asset policy. GET, HEAD and OPTIONS already cache without
cookies or query strings. The three forwarded CORS headers also vary the
cache key. Dropping them risks reusing a response across origins or
preflight requests. No measured saving justifies a behavior change.

## Update AWS infrastructure

The [manual dispatch](../../.github/workflows/deploy-infrastructure.yml) calls
[infrastructure-update](../../.github/workflows/infrastructure-update.yml) from the
same master commit. **All infrastructure** is the default. It includes
all three public endpoint stacks and both existing dashboard bootstrap
stacks. Use **Public endpoints** or **Dashboard infrastructure** only to
isolate a problem. Return to the full preview to catch any missed updates.
The dashboard application, gateway and workflow access stack are outside
these five targets. Leave application releases, CouplingDeploy, import
and incident recovery separate. Keep these templates public and free of
secrets. Summaries show property values and the previous stack templates
are downloadable for 90 days.

### One-time owner setup

1. In GitHub Settings → Environments create `infrastructure-preview` and
   `infrastructure-execution`. Restrict both to the selected branch `master`
   with no tag rule. Leave preview automatic. For execution require a
   reviewer authorized to administer dashboard IAM, include the dispatching maintainer among eligible
   reviewers, leave **Prevent self-review** off and disable administrator
   bypass. No AWS secrets are needed. Protect changes to master, including
   workflow files, Gradle code and actions. These run with job credentials.
2. Review [access.yaml](access.yaml) and the deployed stack IDs below
   before provisioning. The account must already have the GitHub OIDC
   provider. In CloudShell run the following from a clean directory.
   Check that the printed commit is the reviewed master revision.

```bash
export AWS_REGION=us-east-1 AWS_PAGER=""
git clone --depth 1 --branch master https://github.com/robertfmurdock/Coupling.git
cd Coupling/deploy/endpoints
git rev-parse HEAD
aws sts get-caller-identity
aws iam get-open-id-connect-provider --open-id-connect-provider-arn arn:aws:iam::174159267544:oidc-provider/token.actions.githubusercontent.com
for stack in coupling-endpoints-{sandbox,prerelease,prod} ze-great-team-dashboard-{bootstrap,github-bootstrap}; do
  aws cloudformation describe-stacks --stack-name "$stack" \
    --query 'Stacks[0].[StackId,RoleARN,StackStatus]'
done
cat access.yaml
```

Stop if any stack has a service role, a different ID or an update in
progress. Provision only the three workflow roles.

```bash
test "$(aws sts get-caller-identity --query Account --output text)" = 174159267544 &&
  aws cloudformation deploy --stack-name coupling-infrastructure-access \
    --template-file access.yaml --capabilities CAPABILITY_NAMED_IAM
for phase in InfrastructurePreview EndpointExecution DashboardBootstrapUpdate; do
  role="Coupling$phase"
  aws iam get-role --role-name "$role" --query Role.AssumeRolePolicyDocument
  aws iam get-role-policy --role-name "$role" --policy-name "$phase"
  aws iam list-attached-role-policies --role-name "$role"
done
```

The [trust policies](https://docs.aws.amazon.com/IAM/latest/UserGuide/reference_policies_iam-condition-keys.html)
bind repository ID, master ref, reusable workflow path and environment.
The reusable job checks the exact caller path before checkout or AWS
authentication. The separate preview environment also avoids the ordinary
branch subject trusted by CouplingDeploy. Preview can read templates,
create named change sets and inspect them. It cannot execute or pass a
role. Execution requires an [approved deployment](https://docs.github.com/en/actions/how-tos/deploy/configure-and-manage-deployments/review-deployments)
and checks the [run review history](https://docs.github.com/en/rest/actions/workflow-runs#get-the-review-history-for-a-workflow-run)
before requesting AWS credentials.

For public endpoints, IAM limits [execution](https://docs.aws.amazon.com/service-authorization/latest/reference/list_cloudformation.html)
to the three stack IDs and endpoint change set prefix. Each matrix job
requests a narrower session
policy for one stack and change set. Gradle rechecks the exact ARN, run
attempt, stage and stack within that scope.
The execution role can read Cloud Control in us-east-1 (GetResource
requires wildcard scope) with underlying reads limited to endpoint
resources. API Gateway patches and distribution updates require
[CloudFormation as the first service](https://docs.aws.amazon.com/IAM/latest/UserGuide/reference_policies_condition-keys.html#condition-keys-calledviafirst).
Check provider permissions on the first rollout. Investigate denied
operations individually before expanding permissions.

The [dashboard administrator job](../../.github/workflows/dashboard-bootstrap-update.yml)
has a separate workflow identity. Its role can execute updates only on
the two existing bootstrap stack IDs. Its session restricts execution to
the reviewed plans. CloudFormation can update the artifact bucket and
the two dashboard roles. It can also create, describe and tag the
[Current Pairs secret](../dashboard/README.md#admin-setup) through CloudFormation.
Only core can add this specific empty secret. Apply checks the new ARN and
preserves every existing physical ID. Review every trust and inline policy change as
an administrator. A policy change could grant the ordinary application
deployment more authority. This role cannot directly update its own
permissions. Initial provisioning, migration, replacements and recovery
remain administrator operations in CloudShell.

### First live update for each execution role

The [initial five-stack preview](https://github.com/robertfmurdock/Coupling/actions/runs/50885846638)
found no changes. The first real endpoint update and first real dashboard
bootstrap update each own the following checks. Record the run links,
reviewed ARNs, outcomes and remaining gaps on the change that exercises
each role. Keep the default scope. If only one group changes, the other
execution role remains untested.

1. Before approving, verify the master-only environment rules and required
   reviewer. Compare the deployed trust policies with the expected caller,
   reusable workflow, ref and environment. The caller path is checked in
   the workflow. Record any authorized negative tests separately. A policy
   inspection alone cannot prove that AWS rejected a live request.
2. Reject the first review and verify no execution job received credentials
   or changed a stack. Start a fresh dispatch and review the new ARNs.
   Confirm the previous templates are available for recovery. If another
   dispatch overlaps, verify it waits without cancelling the active run.
3. Once all changed jobs are waiting, approve the combined review once.
   Match each executed ARN to that review and confirm the correct role
   and stack ID. Verify unchanged stacks skipped execution. Check parallel
   endpoint jobs, core before OIDC and the readbacks described below
   wherever applicable. For endpoint changes verify live socket updates
   on affected hosts, including the sandbox smoke when sandbox changes.
4. Check recovery readiness against the saved templates and current
   certificates. If a job fails, follow the recovery steps below and
   record sibling outcomes. Only claim rollback or failure isolation
   where observed. Do not introduce a fault or change an idle stack for
   coverage.

### Review and recover

Run **Update AWS infrastructure** on master. Use a fresh dispatch for each
attempt. Concurrent dispatches queue behind the active run and GitHub
may supersede older pending runs. Pause manual edits during the review.
The first unchanged run should show five UPDATE ARNs with no
approval. A preview failure blocks every stage. For changes, check the
commit, ARNs and property details together. Reject unexpected changes.
Approve `infrastructure-execution` once after all changed jobs are waiting.
Rejection stops execution. Each endpoint job applies its reviewed ARN,
compares physical IDs, checks declared properties and both root mappings,
then requests REST health. Confirm authenticated live updates separately
using the sandbox smoke below. Inspect each job even if one fails.

Dashboard preview extends the installed core template with the retained
Current Pairs secret and a read grant to the application execution role.
The GitHub OIDC template adds the [Current Pairs approval](../dashboard/current-pairs-grant.json)
and permission to inspect the secret metadata. Both preserve deployed parameters using the [dashboard manifest](../dashboard/bootstrap.json).
For a template revision change, review and commit the manifest produced by
`./gradlew :deploy:dashboard:dashboardBootstrapUpgrade` before dispatch.
The dashboard job applies core before GitHub OIDC and checks the bootstrap
contracts afterwards. If core fails or its shared outputs change, stop
and preview again. Review the previous templates and active parameters
before any manual dashboard rollback. Keep administrator recovery access
independent of the two dashboard roles.

On failure or cancellation, allow in-flight CloudFormation operations
to settle. Use the following in CloudShell with the full affected stack name and
the exact ARN from the summary.

```bash
export AWS_REGION=us-east-1 AWS_PAGER=""
read -rp 'Stack name: ' stack
read -rp 'Reviewed change set ARN: ' arn
aws cloudformation describe-change-set --stack-name "$stack" --change-set-name "$arn" --include-property-values
aws cloudformation describe-stack-events --stack-name "$stack" --max-items 20
aws cloudformation list-stack-resources --stack-name "$stack"
```

Compare with the baseline and the run's previous templates. Resolve any
rollback failures manually. For stale plans dispatch again. To roll back
a successful endpoint update, restore only the affected stage files from the
artifact in a reviewed master change, retain working certificates and
preview all three again. Clean up abandoned plans after checking that the
run is finished and the ARN is unused.

```bash
aws cloudformation delete-change-set --stack-name "$stack" --change-set-name "$arn"
```

To revoke access, disable the workflow and let active operations finish.
Delete only the access stack in CloudShell. Retain the GitHub environment
protections and the shared OIDC provider.

```bash
export AWS_REGION=us-east-1 AWS_PAGER=""
test "$(aws sts get-caller-identity --query Account --output text)" = 174159267544 &&
  aws cloudformation delete-stack --stack-name coupling-infrastructure-access &&
  aws cloudformation wait stack-delete-complete --stack-name coupling-infrastructure-access
```

For offline decision tests with an in-memory AWS CLI substitute, run
`./gradlew :coupling-plugins:test --tests '*EndpointDeploymentTest' --tests '*DashboardBootstrapTest'`.
The workflow tasks themselves perform live writes.

## Import one stage in CloudShell

Maintainer only. Use the matching template and one-time manifest together.
The commands below use prod as the example. Set `stage` once for
the intended target. Only import into a new stack. Keep endpoint edits
paused during import and keep these stacks outside `cloudFormationUpdate`
and routine release permissions.

| Stage | Template | Import manifest |
| --- | --- | --- |
| sandbox | [sandbox.json](sandbox.json) | [sandbox-import.json](sandbox-import.json) |
| prerelease | [prerelease.json](prerelease.json) | [prerelease-import.json](prerelease-import.json) |
| prod | [prod.json](prod.json) | [prod-import.json](prod-import.json) |

Capture the live records. Compare with the table and template before
proceeding. Cloud Control returns empty strings for root keys and includes
service defaults and read-only properties. The REST import identifier
uses API Gateway's literal `(none)`. Stop on any unexplained difference.

```bash
export AWS_REGION=us-east-1 AWS_PAGER=""
stage=prod
stack="coupling-endpoints-$stage"
aws sts get-caller-identity
# Expect account 174159267544
snapshot_endpoints() (
  set -eo pipefail
  jq -r '.[] | [.ResourceType, (.ResourceIdentifier | join("|"))] | @tsv' "$stage-import.json" |
  while read -r type id; do
    aws cloudcontrol get-resource --type-name "$type" --identifier "$id" |
      jq -eS '.ResourceDescription | {Identifier, Properties: (.Properties | fromjson)}'
  done
)
snapshot_endpoints > "$stage-before.json" && cat "$stage-before.json"
aws cloudformation list-stack-resources --stack-name "coupling-server-$stage" \
  --query 'StackResourceSummaries[?LogicalResourceId==`ApiGatewayRestApi` || LogicalResourceId==`WebsocketsApi`].[LogicalResourceId,PhysicalResourceId]'
```

Check the [viewer certificate](https://docs.aws.amazon.com/AWSCloudFormation/latest/TemplateReference/aws-properties-cloudfront-distribution-viewercertificate.html)
before creating a change set. The readback includes a false default flag.
Omit that key from the template because CloudFront counts it as a second
certificate choice during import tagging. Require true from this check.

```bash
jq -e '.Resources.SocketDistribution.Properties.DistributionConfig.ViewerCertificate |
  (keys - ["SslSupportMethod","MinimumProtocolVersion"]) == ["AcmCertificateArn"]' "$stage.json"
```

Keep the manifest's identifier order for the snapshot. Create only an
[import change set](https://docs.aws.amazon.com/AWSCloudFormation/latest/UserGuide/import-resources-manually.html).

```bash
aws cloudformation create-change-set --stack-name "$stack" --change-set-name adopt \
  --change-set-type IMPORT --template-body "file://$stage.json" \
  --resources-to-import "file://$stage-import.json"
aws cloudformation wait change-set-create-complete --stack-name "$stack" --change-set-name adopt
aws cloudformation describe-change-set --stack-name "$stack" --change-set-name adopt \
  --query '[Status,StatusReason,Changes[].ResourceChange]'
```

Stop for review. Require CREATE_COMPLETE and exactly five Import actions
matching the manifest with no other change. Discard an incorrect plan
with `aws cloudformation delete-change-set --stack-name "$stack" --change-set-name adopt`.
Only after approval run the following.

```bash
aws cloudformation execute-change-set --stack-name "$stack" --change-set-name adopt
aws cloudformation wait stack-import-complete --stack-name "$stack"
aws cloudformation list-stack-resources --stack-name "$stack"
snapshot_endpoints > "$stage-after.json" && diff -u "$stage-before.json" "$stage-after.json"
```

Require IMPORT_COMPLETE, unchanged IDs and matching properties apart
from reviewed stack metadata. On failure inspect
`aws cloudformation describe-stack-events --stack-name "$stack"`.
Allow import rollback to finish and confirm ownership before retrying.
To relinquish ownership after success, review removal with Retain intact.
For this standalone five-resource stack only, after confirming all five
still have Retain and no other resources exist, the maintainer can use
`aws cloudformation delete-stack --stack-name "$stack"` and repeat the
snapshot. Never delete individual endpoints to repair an import.

```bash
drift=$(aws cloudformation detect-stack-drift --stack-name "$stack" --query StackDriftDetectionId --output text)
aws cloudformation describe-stack-drift-detection-status --stack-drift-detection-id "$drift"
# Repeat the status request until DETECTION_COMPLETE
aws cloudformation describe-stack-resource-drifts --stack-name "$stack"
aws cloudformation create-change-set --stack-name "$stack" --change-set-name unchanged \
  --change-set-type UPDATE --template-body "file://$stage.json"
aws cloudformation wait change-set-create-complete --stack-name "$stack" --change-set-name unchanged
aws cloudformation describe-change-set --stack-name "$stack" --change-set-name unchanged \
  --query '[Status,StatusReason,Changes]'
```

Expect the last waiter to fail specifically because there are no changes.
Never execute this UPDATE. Investigate drift and compare records directly
for [unsupported checks](https://docs.aws.amazon.com/AWSCloudFormation/latest/UserGuide/resource-import-supported-resources.html).
Repeat TLS, health, Slack URL, asset and CLI checks on the affected hosts.
Verify live updates in that stage. For sandbox run
`./gradlew :e2e:sandboxWebSocketSmoke --rerun` from the checkout.
Check ownership and snapshots again after an ordinary release.

For later changes, read API IDs from the application stack as above.
Keep the socket mapping and execute-api origin in sync. Check ACM ARNs
against the regional domains and CloudFront viewer before changing a
certificate. Use the [combined preview](#update-aws-infrastructure) for updates.
Preserve the prior template and working certificates for rollback. Stop on replacement or deletion of a public resource.
