# CPL-74 — Deploy Coupling with direct CloudFormation

**Work card protocol: 2**

## Goal and constraints

Replace Serverless Framework in the AWS release path with an in-place
CloudFormation update of the existing stacks, following
[CPL-72](../work_completed/CPL-72-SERVERLESS_IAC_REPLACEMENT_PLAN.md). Keep
the same Gradle release command, CI trigger, checks, versioned asset
publication, deployment targets, endpoints, data namespaces, and operating
workflow. Use an ordinary current deploy as the baseline for disruption.
Run real deployments through the existing GitHub Actions release workflow.
Use the current AWS role and buckets. Let AWS permissions determine which
resource operations can run; do not duplicate that policy with a hand-written
resource-change allowlist. Local development and test runner selection are
outside this scope.

## Feature flow

- **Gradle package → ZIP and template.** The deployment convention assembles
  the Kotlin/JS executable. The local `:deploy:<stage>:cloudFormationPackage`
  task produces the Lambda ZIP and a template from the shared resource
  declaration and stage JSON. The stage configuration supplies the existing
  WebSocket deployment logical ID and DynamoDB prefix. At release, resolve the
  Lambda parameters with the current precedence and keep secret values out of
  comparison artifacts and logs.
- **Package → existing bucket → existing CloudFormation stack.** The
  `:deploy:<stage>:cloudFormationUpdate` task resolves release inputs, uploads
  the archive by content hash, reviews an update change set, and waits for the
  existing stack update. It is ready for local simulation and will be called by
  the GitHub Actions release at cutover. Preserve the stable logical and
  physical IDs, including the two gateways, WebSocket stage, Lambda names,
  execution role, policies, and
  deployment bucket. Rotate release-scoped REST deployment and Lambda
  version IDs as needed. Use the published ZIP bytes for `CodeSha256`.
- **Existing endpoints → existing handlers.** HTTP and socket domains keep
  their existing mappings. The same functions handle HTTP, WebSocket
  lifecycle and asynchronous `notifyConnect`. The release remains compatible
  with existing data, integrations, and the current recovery baseline.

## Acceptance evidence

- The package-only path reproduces the current executable manifest and
  accounts for template differences across all three stacks. Evidence covers
  stable IDs, release-scoped resources, artifact hashes, configuration
  precedence, and secret handling. Rendering the same release twice gives
  identical inputs.
- The release reports the AWS change set, then submits it to CloudFormation.
  CloudFormation and the deploy role determine whether AWS can apply the
  proposed state. AWS errors fail the release and CloudFormation handles stack
  rollback. Review output does not include property values.
- A successful authorized release verifies HTTP health, an authenticated read
  and write in the intended data namespace, and socket authorization,
  initial state, broadcast, and disconnect. Compare HTTP availability and
  socket reconnects with an ordinary deployment and record evidence gaps.
  Confirm the recovery procedure and artifact retention before retiring the
  prior deployment path.

## Plan

1. **Verify recovery through a new commit on `master`.** Use the standard
   GitHub Actions release for every step in the recovery rehearsal below.
   Keep the compiled Framework template and its ZIP in the existing deployment
   bucket. Enable the normal Lambda version window in code after recovery
   verification. Preserve the S3 artifacts needed for recovery.
2. **Retire superseded deployment wiring.** Remove the old path in the slice
   where its last supported use ends. Check for remaining non-deployment
   consumers before removing any shared tooling or credential reference.
   Apply the [last-use rule](../../AGENTS.md#contribution-protocol) and the
   [closeout procedure](../context/WORK_CHECKLIST.md#resume-deliver-and-close).

## Recovery rehearsal

1. Record the exact `master` commit, Actions run, and release version for
   a known-good CloudFormation release. Verify health on all three stages
   and exercise the authenticated sandbox fixture. Record the baseline
   behavior that the next release will change.
2. Land a small, reversible server change on `master` with a visible,
   harmless effect and no data migration. Let the normal release finish.
   Verify that the run checked out the intended commit, updated all three
   stacks, and served the changed behavior. Hold other changes to `master`
   between the rehearsal releases so each tested revision is unambiguous.
3. Revert that change in a new commit on `master` and let the normal release
   run again. Verify the checked-out revert commit, its new release version,
   and the completed updates on all three stacks. Confirm the baseline
   behavior is restored and rerun health and the authenticated sandbox
   read/write and WebSocket checks.
4. Record the commits, Actions runs, observed behavior, and any gaps here.
   This rehearses service recovery through a forward release of known-good
   code and configuration. CloudFormation's automatic rollback after an AWS
   failure is a separate behavior.

## Execution log

- CPL-72 compared the deployed stacks and local Framework package with a
  direct CloudFormation candidate. The rendered updates preserved the
  stable resource IDs and reproduced ordinary production release churn.
  Effective permissions, change-set behavior, and live continuity remain
  implementation checks.
- The package-only task renders all three stacks from one shared template
  and the existing stage configurations. The WebSocket deployment logical
  IDs live in stage JSON, so a new target can reuse the renderer with its
  own configuration. Gradle release targets remain explicitly registered.
  All three templates match the CPL-72 deployed baselines after normalizing
  the five Lambda version IDs, REST deployment ID, and ZIP hash.
  CloudFormation template validation reports `CAPABILITY_NAMED_IAM`.
  A fresh Framework package for each stage matched all 18 executable paths
  and their bytes. Each ZIP and template reproduced byte-for-byte from the
  same assembled executable. Separate upstream compiles produced a difference
  in the generated `app.js`.
  Lambda values are represented as `NoEcho` parameters. Resolving those
  values and including configuration changes in release identity belong to
  the release wiring. The release dry run still schedules Framework deployment
  after client assets and before CLI assets across the three targets. The
  owner confirmed that the real cutover must run through GitHub Actions.
- Package preflight now checks the shared Lambda source declaration against
  each function's template environment. The declaration carries the existing
  precedence, including stage-scoped credential paths, unscoped optional SSM
  paths, and empty defaults. Packaging uses placeholders for external inputs
  and produces no resolved parameter values. The release still needs the
  CI input and SSM adapters, including a distinct result for an absent SSM
  parameter versus a failed lookup.
- The [ordinary GitHub Actions release](https://github.com/robertfmurdock/Coupling/actions/runs/46914733933)
  reported Serverless deploy durations of 41 seconds for sandbox and prod and
  51 seconds for prerelease. Service availability and WebSocket reconnects
  were unmeasured during that run.
- The direct update task now consumes the package, the GitHub Actions release
  inputs, and SSM. It looks up the current bucket on the existing stack and
  retains previous artifacts. The task creates an update change set, checks
  for unexpected resource changes, and executes the reviewed change set.
  Local tests use simulated AWS responses. The active release still uses
  Serverless pending GitHub Actions cutover and AWS review.
- The Testmints review moved change-set rejection tests to the update
  operation. Bypassing the review guard made those scenarios fail. The
  parameter tests now use exact SSM paths, and the template tests check
  archive hashes and the parameter names consumed by the update request.
- The same Actions release command can select direct CloudFormation for all
  three stacks. Before the initial update the task checks that the active
  Framework ZIP and compiled template are still in the existing bucket.
  Resolved configuration contributes a keyed fingerprint to Lambda version
  identities. The first direct release retains all versions. After recovery
  verification, cleanup keeps eleven published versions, current and prior
  stack versions, and both kinds of Lambda alias targets. S3 cleanup is
  deferred so recovery artifacts remain available. Compared release graphs
  preserve checks and client → stack updates → CLI asset order. The direct
  graph drops Framework packaging, warmup, and prune dependencies.
- The cutover is selected in the release code so the revision being deployed
  determines the deployment path. Removed the GitHub repository variable
  wiring. The first direct release still retains all Lambda versions.
- The first direct-cutover run
  ([Actions run 47006808523](https://github.com/robertfmurdock/Coupling/actions/runs/47006808523),
  commit `9c7a07de2`) stopped at change-set review because CloudFormation
  reported unchanged API Gateway integrations, Lambda permissions, and the
  notify-connect IAM policy as modified through dynamic Lambda ARN references.
  The guard rejected the first API Gateway method change before executing any
  stack update. The workflow had already published versioned release assets
  and created three available, unexecuted stack change sets. They remain in
  AWS for review; no stack change was executed.
- Tightened the review to accept only the observed Lambda-dependent resources
  when their dependent properties and backing Lambda function names are equal
  in the current and proposed templates, and when the exact change detail,
  cause, replacement, and recreation values match the known resource. Any
  dependent property drift or other CloudFormation change remains rejected.
  Rejected change sets are deleted by the task while preserving the review
  failure if cleanup itself fails. Testmints scenarios cover all ten observed
  references, a mismatched cause, and actual dependent-property drift. The
  full `./gradlew check` gate passes locally. A new Actions run must verify the
  guard against the real change set before the release path can be considered
  deployment-verified.
- The follow-up release
  ([Actions run 47013270993](https://github.com/robertfmurdock/Coupling/actions/runs/47013270993),
  commit `c676def1c`) passed. CloudFormation reviewed the expected method,
  permission, WebSocket integration, and notify-connect policy references,
  then updated `coupling-server-prod`, `coupling-server-sandbox`, and
  `coupling-server-prerelease`. The workflow's separate dashboard deployment
  and verification job also passed. Direct GETs to each stage's
  `/api/health` endpoint returned HTTP 200 after deployment.
- This verifies release execution and basic HTTP health. Authenticated data
  read/write, socket authorization and lifecycle, and recovery by releasing
  known-good code through Actions were not exercised. Keep the first-release
  Lambda version retention and S3 rollback artifacts until those checks pass;
  do not retire the Serverless path yet. The three change sets left by the
  earlier rejected run were available at that time; their status after this
  successful update has not been rechecked.
- Signed-in sandbox browser verification confirmed that a newly saved party
  appeared in the party list and that a newly saved player remained visible
  after returning to the party's current-pairs view. The current-pairs view
  initially displayed `Not connected`, then showed two viewers and the signed-
  in viewer after a short delay. Future agents checking the socket should wait
  briefly for it to engage before treating the initial status as a failure.
  A second player was then saved in one tab, but the other tab did not show the
  new player and later showed one viewer; broadcast and reconnect behavior need
  a cleaner check. During browser recovery, a second empty test party was also
  saved. Both test parties remain in sandbox because no recoverable deletion
  flow was established. No release action was taken.
- The maintainer clarified that deployment should stay simple and rely on AWS
  permissions, without a second allowlist for CloudFormation resource changes.
  The current `CouplingDeploy` role has CloudFormation full access, API Gateway
  administrator, Lambda full access, and IAM policy management. The sandbox
  stack has no separate CloudFormation execution role. The release continues
  to create and report an AWS change set, then execute it and wait for AWS to
  complete or fail the stack update.
- 2026-12-05. A direct protocol smoke test with the dedicated test account
  created a disposable sandbox party and read it back through GraphQL. On
  the deployed WebSocket custom domain, an unauthenticated upgrade was
  rejected. Authenticated sessions received initial presence, both received
  a saved pair assignment, and the remaining session received the presence
  changes when the second socket disconnected and reconnected. The probe
  verified removal of its fixture parties. This covers server-side socket
  behavior in sandbox. Browser reconnection during deployment, comparison
  with the ordinary release, and recovery through Actions remain unverified.
  Use the deployed WebSocket hostname at its root. The SDK fixture's
  `/api/websocket` path applies to the local runner. Exercise broadcast with
  a valid, nonempty pairing set. A player save is insufficient evidence of
  the pair-assignment event.
- Recovery rehearsal baseline. [Actions run 47479501929](https://github.com/robertfmurdock/Coupling/actions/runs/47479501929)
  updated all three stacks for release `1.1.976` at `6cc052404`.
  All three `/api/health` endpoints returned HTTP 200 without
  `X-Coupling-Recovery`. The rehearsal change adds
  `X-Coupling-Recovery: CPL-74` to that route. The revert must remove it.
- [Actions run 47527476791](https://github.com/robertfmurdock/Coupling/actions/runs/47527476791)
  released `1.1.977` from `dd4da8d99` and updated all three stacks.
  Each deployed `/api/health` endpoint returned HTTP 200 with
  `X-Coupling-Recovery: CPL-74`.
- [Actions run 47529033819](https://github.com/robertfmurdock/Coupling/actions/runs/47529033819)
  released `1.1.978` from `68fbde2fa`, which includes the recovery commit
  `e5bf4b7cb` and a separate client route-readiness change. CloudFormation
  updated all three stacks, and each deployed `/api/health` endpoint returned
  HTTP 200 without the marker. This verifies that a revert on `master`
  restored the observed server behavior through the normal release workflow.
  Sandbox rejected an unauthenticated socket upgrade after recovery.
  The authenticated post-recovery smoke test remains open. The existing
  Gradle fixtures target the local runner, and the CPL-86 disposable-party
  helper owns cleanup but leaves authentication and target selection to its
  caller.
- The opt-in `:e2e:sandboxWebSocketSmoke` task reused the E2E credential
  provider and CPL-86 disposable-party helper. Against sandbox on release
  `1.1.978`, the authenticated smoke verified API write and readback,
  initial presence, pair-assignment broadcast to both sockets, disconnect,
  reconnect, and removal of the fixture party. This completes the
  post-recovery sandbox smoke checks. Browser continuity during a deployment
  and comparison with the ordinary release remain unmeasured.
- 2026-12-07 — Enabled the normal Lambda version window now that recovery is
  verified. `cloudFormationUpdate` prunes after each stack update. Each
  function keeps its newest eleven published versions, plus current and prior
  stack versions and alias targets. Before this release, every function in all
  three stacks had 44 published versions. The first pruning release is
  expected to delete about 33 per function. S3 artifacts are untouched.
- [Actions run 47909510333](https://github.com/robertfmurdock/Coupling/actions/runs/47909510333)
  released `1.1.989` from `b9e22626b` with pruning enabled. All 15 functions
  across the three stacks now have 12 versions: `$LATEST` plus the newest
  eleven. Before the release each had 44 published versions. The versions the
  stacks reference were kept, for example prod api 4148. The prod stack is
  `UPDATE_COMPLETE`, and all three `/api/health` endpoints returned HTTP 200.
- 2026-12-07 — Retired the Serverless Framework deploy path. The local Express
  runner (CPL-73) had already removed the last non-deployment use. The disabled
  release-graph entries (`serverlessPackage`, `prune`, `serverlessDeploy`) were
  the last uses of `copyServerYml`, `ServerlessConfigTask`, the deploy copy
  tasks, `useServerlessAccessKey`, and `:server:serverlessWarmup`. Removed them
  along with `server/serverless.yml`, the `serverless` npm dependency, and the
  Framework rollback-artifact check in `updateCloudFormation`. That check
  became a no-op once every function's code key moved under `cloudformation/`.
  Tests that only exercised the Framework template were removed with
  `jackson-yaml`, whose last use they were. The Lambda environment contract test
  now checks the template against `lambda-environment.json`. The release dry
  run keeps client upload → three `cloudFormationUpdate` tasks → CLI upload,
  with no Framework tasks. The `serverless-http` adapter, the handler export
  names, and the `ServerlessDeploymentBucket` logical ID stay, because renaming
  deployed resource IDs would replace them. Removed `server/.gitignore`, which
  only ignored Framework `.serverless` output. The `Architecture.md` local
  log query now reads the `express` Compose service; it had named the removed
  `serverless` service since the CPL-73 runner switch. Owner cleanup outside
  the repository: the unused `SERVERLESS_ACCESS_KEY` GitHub secret and the
  `/local/SERVERLESS_ACCESS_KEY` SSM parameter.
