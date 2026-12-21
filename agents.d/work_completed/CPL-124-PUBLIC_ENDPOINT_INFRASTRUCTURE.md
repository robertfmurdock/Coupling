# CPL-124 — Simplify public endpoints and manage them with CloudFormation

**Work card protocol: 4**

## Time

**Started:** 2026-12-21 12:26 EST (local shell clock).

**Initial estimate (2026-12-16; low confidence):** 3 days. Covers the cost
review, a sandbox import and staged adoption of similar resources. Assumes
existing usage data and in-place imports suffice. Unknown consumers or
redesign could add effort. Excludes waits for owner review and propagation.
[CPL-74](CPL-74-DIRECT_CLOUDFORMATION_DEPLOYMENT.md)
established the application deployment path but left public mappings intact.

**Actuals (2026-12-21, EST).** Started 12:26, pushed at about 13:58 and
verified the release at 14:06 on master. About 1 hour 40 minutes elapsed,
including a roughly 50-minute gap before the first CloudShell import.
Estimated 30–50 minutes focused from shell times, commits, owner actions
and AWS events. Owner effort during the gap and December 16 planning
time are uncertain. Reusing one import pattern and finding no worthwhile
routing redesign kept this well below three days.

## Goal and constraints

Reduce avoidable AWS spend and resources before putting the retained
Coupling endpoints under version control. Manage long-lived routing in a
separate CloudFormation stack, independent of routine application releases
and their permissions. Preserve public URLs, stage isolation, callbacks,
availability, managed renewal and the TLS protections from
[CPL-77](CPL-77-COUPLING_TRANSPORT_CRYPTOGRAPHY.md).

Reference ACM certificates by ARN. Leave external DNS and `www.zegreatrob.com`
with their owners. Assess the shared asset distribution separately, including
non-Coupling consumers. Coordinate attachment changes with
[CPL-119](CPL-119-CHROME-TRUST-MIGRATION.md) and capture the effective
configuration after migration before importing each affected resource.
The maintainer reviews and executes cloud changes in CloudShell under the
[project access rules](../../AGENTS.md#commands-and-constraints).

## Feature flow

- Browser, SDK, CLI and callbacks → REST custom domain and mapping →
  stage API → Lambda. The [application stack](../../server/deploy/cloudformation.json)
  continues to own APIs, stages, routes and functions.
- Browser → socket hostname → CloudFront → WebSocket API → live updates.
  All three distributions connect to execute-api and forward the viewer
  host. The regional root mappings select the stage.
- Browser and CLI → shared asset hostname → CloudFront → versioned downloads.
  Preserve cache behavior and access controls for each consumer.
- Maintainer → reviewed change set → endpoint stack → retained domains,
  mappings and distributions. Document how the stack obtains stage API IDs,
  origins and certificate ARNs and how to update or recover them independently.

## Acceptance evidence

- For sandbox, prerelease and production, map each hostname to DNS, actual
  origin, mapping, certificate, consumers, owner and recovery use. Record
  what to retain, simplify, retire or leave external and why.
- Rank opportunities by expected net monthly savings, resources removed,
  maintenance effort and risk. Use a representative dated billing and traffic
  window. Compare request, transfer and origin costs, including costs shifted
  to another service. Separate measured spend, estimates and unknowns.
  Report resource reductions even where dollar savings are zero or unclear.
- For each adopted resource, compare live settings and physical IDs before
  and after import. A subsequent unchanged change set should propose no
  changes. Check drift where supported and compare configuration directly
  elsewhere. Confirm ordinary releases leave endpoint ownership intact.
- Verify hostname and chain, stage routing, callback URLs, asset and CLI
  downloads and live updates on affected paths. In sandbox force a fresh
  `./gradlew :e2e:sandboxWebSocketSmoke --rerun`. Record actual resource
  count changes and the basis for any projected or observed savings.

## Outcome

All 15 resources are managed through [three endpoint stacks](../../deploy/endpoints/README.md).
Public URLs and routing stayed intact. No resources were retired or
savings claimed. [CPL-133](../work/CPL-133-ENDPOINT_DEPLOYMENT.md)
covers future deployment automation. The maintainer still owns review
of the full ACM Health notice and January 15 association recheck.

## Execution log

- 2026-12-16. The three deployed application stacks own the APIs but omit
  custom domains, mappings, distributions and certificates. Sandbox
  distribution `E155H72X8X1574` targets `0utgt7xzyi.execute-api.us-east-1.amazonaws.com`
  while the regional socket domain maps to that API's sandbox stage.
  This makes the parallel route worth investigating. Its cost and other
  consumers are unknown.
- 2026-12-16. Recheck ACM associations by January 15, 2027 before
  considering cleanup. The prior prerelease socket wildcard `fa80657f`
  still listed three load balancers in service account 392220576650
  (`prod-iad-1-cdws-107`, `-115`, `-58`). Both the regional custom domain
  and CloudFront now reference `82b60dc5`. Check the full Health event
  for any additional instructions since the notification was truncated.
  Leave service-owned resources and rollback certificates intact.
- 2026-12-16. The maintainer set continuous 90-day CloudWatch Logs retention
  in us-east-1. Readback confirmed 90 days on all 15 Coupling Lambda log
  groups, five each in sandbox, prerelease and production. The application
  stacks own the groups. Retention stays outside the template because
  `CouplingDeploy` lacks permission to set or remove it. We kept those
  permissions out of routine deployments. The maintainer needs to set
  retention separately for any new or recreated group.
- 2026-12-16. The maintainer removed the inactive ECS log group
  `/ecs/first-run-task-definition` (3.1 GB) and completed the
  [CPL-74](CPL-74-DIRECT_CLOUDFORMATION_DEPLOYMENT.md)
  cleanup. Verified removal of the SSM parameter `/local/SERVERLESS_ACCESS_KEY`
  and the GitHub Actions secret `SERVERLESS_ACCESS_KEY`. Revocation at the
  issuer was not verified. A one-time deletion removed 20,544 legacy
  `serverless/` objects (17.84 GB) dated before September 17 UTC across
  the three deployment buckets. Each retained 378 legacy objects and
  all 54 current `cloudformation/` objects. No S3 expiration rule was added.
- 2026-12-21. [Inventory and November cost review](../../deploy/endpoints/README.md)
  found no worthwhile routing cut. AllViewer preserves the socket host
  with no stage path, so keep all three regional mappings. No infrastructure
  changed or savings realized. The old prerelease ACM certificate still
  lists the same three load balancers. Health API returned SubscriptionRequiredException.
  Maintainer to check the full event in the console.
- 2026-12-21. Pre-import baseline. OpenSSL verified all seven hostnames
  and chains with X25519MLKEM768. Three REST health routes returned 200.
  Fresh sandbox smoke covered presence, assignment, reconnect and cleanup.
  Version 1.1.1070 index returned 200 and sandbox CLI redirects delivered
  JVM and JS archives of 27,000,227 and 1,859,592 bytes. Slack URL construction
  checked in source only. Provider registrations remain unverified.
  Cloud Control read all five sandbox identifiers. CloudFormation validated
  the template and listed matching identifier keys. Import remains untested.
- 2026-12-21 18:26 UTC. The first five-action import rolled back during
  CloudFront tagging. [Certificate selector review](../failure-log.md#2026-12-21--sandbox-endpoint-import-rolled-back)
  explains the fix. Stack ROLLBACK_COMPLETE with zero resources. Five
  routing configurations matched the baseline and live sandbox updates
  worked. Clear the empty failed stack before retrying with the ACM-only
  template. SocketDomain still showed the failed stack’s system tags.
- 2026-12-21 18:35 UTC. Corrected sandbox import reached IMPORT_COMPLETE.
  All five physical IDs matched the proposal. Cloud Control matched the
  pre-import configuration except for expected stack tags on both domains.
  The socket tags now identify the new stack. No endpoints added or removed.
  Sandbox REST, socket and assets retained DNS and verified hybrid TLS.
  Health and the Slack callback page returned 200. Fresh sandbox smoke
  verified live updates and cleanup. Both CLI redirects delivered 1.1.1072
  and its index loaded. The 1.1.1070 archives retained their original sizes.
  The application stack update at 17:36 UTC preceded the 18:33 UTC import.
- 2026-12-21 18:36 UTC. Sandbox drift detection completed IN_SYNC for
  both mappings, socket domain and distribution. The omitted REST domain
  matched directly through Cloud Control. The unchanged UPDATE preview
  failed specifically because there were no changes. Nothing to execute.
  Prerelease files preserve its HTTP/3 support, PriceClass_100, origin ID
  and Name tag. All explicit properties matched live records. No import yet.
- 2026-12-21. Refreshed prerelease and production baselines before adoption.
  [Production files](../../deploy/endpoints/prod.json) preserve HTTP/2,
  PriceClass_All and both existing ACM attachments. The ten physical
  identifiers and explicit properties matched Cloud Control. Both stages
  served verified hybrid TLS on REST and socket hosts. Health and Slack
  callback pages returned 200 and CLI downloads delivered 1.1.1072
  (JVM 27,000,440 bytes and JS 1,861,285 bytes). These probes do not
  exercise provider callbacks or authenticated broadcasts.
- 2026-12-21 18:48 UTC. Prerelease reached IMPORT_COMPLETE. All five
  physical IDs matched. Only the expected ownership tags on the two
  domains differed from the snapshot. CloudFront reported Deployed.
  DNS, hybrid TLS, health, callback page, asset index and CLI downloads
  matched the baseline. No endpoint was added or removed.
  Temporarily targeting the disposable sandbox fixture at both prerelease
  URLs verified authenticated presence, two-client assignment broadcasts,
  disconnect, reconnect and party cleanup. Restored sandbox targets.
- 2026-12-21 18:50 UTC. Prerelease drift detection reported IN_SYNC
  for four resources. Direct readback matched for the REST domain too.
  The unchanged UPDATE preview found no changes.
- 2026-12-21 18:55 UTC. Production reached IMPORT_COMPLETE. All five IDs
  and settings matched apart from expected domain ownership tags.
  CloudFront reported Deployed. DNS, hybrid TLS, health, Slack callback
  page, asset index and CLI downloads matched the baseline. Across all
  three stages 15 resources changed ownership, zero were removed and
  no cost saving is claimed.
  Temporarily targeting the disposable fixture at production verified
  authenticated presence, assignment broadcasts, reconnect and cleanup.
  Restored sandbox targets.
- 2026-12-21 18:56 UTC. Production drift detection reported IN_SYNC for
  both mappings, the socket domain and distribution. Direct readback
  matched all five post-import records, including the REST domain.
  The unchanged UPDATE preview found no changes. All three application
  stacks last updated at 17:36 UTC, before endpoint adoption.
- 2026-12-21 19:05 UTC. [Release 1.1.1073](https://github.com/robertfmurdock/Coupling/actions/runs/50875112943)
  updated all three application stacks. Endpoint stack timestamps stayed
  at import, all 15 physical IDs and settings matched, and every health
  URL returned 200. CLI redirects selected the new version in every stage.
  Fresh sandbox live updates and cleanup succeeded.

## Closeout review

- Ownership and design review traced the maintainer’s import manifests
  to each retained domain, mapping and distribution. The new templates
  reference existing ACM ARNs and API IDs. The [application template](../../server/deploy/cloudformation.json)
  still owns APIs and stages. Separate files preserve actual origin IDs,
  HTTP versions and price classes. No flag or UI behavior changed.
- Verification review compared the full change with AWS readback,
  including the REST domains omitted from drift detection. The existing
  [socket smoke](../../e2e/src/jsSandboxSmoke/kotlin/com/zegreatrob/coupling/e2e/test/SandboxWebSocketSmoke.kt)
  reads back its own party, checks presence and assignment delivery to
  both sockets, reconnects and verifies deletion. Callback page checks
  cannot attest to provider registrations or future certificate renewal.

## Retro

The useful result was proving a release can change the application while
leaving public routing alone. I gave too much weight to template validation
on the first sandbox attempt. The corrected certificate check now tests
the input shape that the CloudFront handler rejected. Keeping the socket
mappings avoided risking live updates for no measurable saving.
