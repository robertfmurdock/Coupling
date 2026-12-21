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
certificate. Update the stage file separately via a reviewed UPDATE
change set. Preserve the prior template and working certificates for
rollback. Stop on replacement or deletion of a public resource.
