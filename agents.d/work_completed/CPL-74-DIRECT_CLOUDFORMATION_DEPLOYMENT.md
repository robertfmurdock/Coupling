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

A push to `master` releases the server through the existing workflow. CI runs
`./gradlew check release`, and `release` is finalized by each stage's `deploy`.

```mermaid
flowchart LR
    CI["CI · main.yml check release"] -->|release version| Client["Release · client uploadToS3"]
    Client --> Pkg("Deploy · cloudFormationPackage")
    Pkg -->|Lambda ZIP + template| Upd("Deploy · cloudFormationUpdate")
    Upd -->|ZIP by content hash| Bucket["AWS · existing deployment bucket"]
    Upd -->|reviewed change set| Stack["AWS · coupling-server-stage stack"]
    Stack -->|stack-update-complete| Prune("Deploy · Lambda version pruning")
    Prune --> Cli["Release · cli uploadToS3"]
```

Rounded boxes were introduced by CPL-74. Square boxes are existing stages.
Each of the three `:deploy:<stage>` modules (`prod`, `sandbox`, `prerelease`)
runs the same path against its own stack. HTTP and socket domains keep their
existing mappings, and the same five functions handle HTTP, WebSocket
lifecycle, and asynchronous `notifyConnect`.

### Component map

- **Deploy · cloudFormationPackage.** CPL-74 introduced
  [`CloudFormationTemplateTask`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationTemplateTask.kt#L19)
  and [`renderCloudFormation`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationTemplateTask.kt#L74).
  It renders the shared resource declaration
  [`server/deploy/cloudformation.json`](../../server/deploy/cloudformation.json)
  with the stage JSON and DynamoDB policy. It preserves stable logical and
  physical IDs, rotates the REST deployment and Lambda version IDs per release,
  and uses the archive bytes for `CodeSha256`. Lambda environment values
  become `NoEcho` parameters. The deploy convention's reproducible
  `cloudFormationArchive` zips the assembled server executable.
  [Packaging](https://github.com/robertfmurdock/Coupling/commit/0b4b00005) ·
  [Configuration preflight](https://github.com/robertfmurdock/Coupling/commit/73f0f0534).
- **Deploy · cloudFormationUpdate.** CPL-74 introduced
  [`CloudFormationUpdateTask`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationUpdateTask.kt#L25)
  and [`updateCloudFormation`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationUpdateTask.kt#L128).
  It resolves parameters through
  [`lambdaParameters`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/LambdaParameters.kt#L5)
  with the former precedence (CI inputs, stage config, SSM, empty defaults),
  using [`lambda-environment.json`](../../server/deploy/lambda-environment.json).
  It looks up the existing `ServerlessDeploymentBucket` and uploads the ZIP
  under `cloudformation/<stack>/<sha>/`. It creates an update change set,
  reports each change without property values, executes it, and waits for
  the stack update. AWS permissions and CloudFormation rollback decide what
  applies.
  [Update operation](https://github.com/robertfmurdock/Coupling/commit/d00070a56) ·
  [Release wiring](https://github.com/robertfmurdock/Coupling/commit/770926f53) ·
  [AWS decides applicability](https://github.com/robertfmurdock/Coupling/commit/ec6f60c99).
- **Deploy · Lambda version pruning.** CPL-74 introduced
  [`withLambdaConfigurationIdentity` and `prunableLambdaVersions`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationReleasePolicy.kt).
  A keyed digest of the resolved configuration renames the Lambda version
  resources, so a configuration-only change still publishes new versions.
  After the stack update, each function keeps its newest eleven published
  versions, plus stack-owned and alias versions.
  [Pruning enabled](https://github.com/robertfmurdock/Coupling/commit/b9e22626b).
- **Release ordering, extended.** The
  [deploy convention](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy.gradle.kts)
  finalizes `release` with each stage's `deploy` and keeps the CLI upload
  after it. The existing
  [CI release step](../../.github/workflows/main.yml#L83) is unchanged.
- **Verification fixture.** CPL-74 added the opt-in
  `:e2e:sandboxWebSocketSmoke` task with
  [`SandboxWebSocketSmoke`](../../e2e/src/jsSandboxSmoke/kotlin/com/zegreatrob/coupling/e2e/test/SandboxWebSocketSmoke.kt).
  It reuses the E2E credentials and the CPL-86 disposable party against the
  deployed sandbox.
  [Fixture](https://github.com/robertfmurdock/Coupling/commit/130e79db4).
- **Removed.** The Serverless Framework package, prune, and deploy tasks, with
  their config rendering, access key, warmup, `server/serverless.yml`, and npm
  dependency. Also the Framework rollback-artifact check.
  [Retirement](https://github.com/robertfmurdock/Coupling/commit/bf5629505).
  The `serverless-http` adapter and handler export names remain, as does the
  `ServerlessDeploymentBucket` logical ID.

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

## Test walkthrough

A maintainer pushes to `master` and needs the release to reach all three
stacks safely, or fail without damage. Follow that release inward.

1. **Release ordering and live stacks.** No automated test covers the
   deployed release. Its evidence is the Actions runs in the Execution Log:
   the cutover, the recovery rehearsal, the pruning release, and the
   retirement release. The opt-in sandbox smoke exercises authenticated HTTP
   write and readback, socket authorization, presence, pair-assignment
   broadcast, disconnect, and reconnect against the deployed stack.
2. **cloudFormationUpdate.** A code and runtime update runs the exact AWS
   sequence: bucket lookup, content-hash upload, change set, review,
   execute, and wait. Reviewed removals and replacements pass to AWS. A
   refused execution stops before waiting for the stack. Review reports omit
   property values even when AWS returns them. Lambda-reference changes and
   the default-endpoint change both execute.
   [`executes reviewed code and runtime updates on the existing stack`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationReleaseInputsTest.kt#L127) ·
   [`passes reviewed resource removals and replacements to CloudFormation`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationReleaseInputsTest.kt#L167) ·
   [`stops when AWS refuses to execute the reviewed change set`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationReleaseInputsTest.kt#L184) ·
   [`reports every AWS reviewed change without exposing target values and executes the change set`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationReleaseInputsTest.kt#L96).
3. **Lambda parameters.** Resolution follows the former precedence and keeps
   empty strings. A missing required value names its key. An SSM access
   failure propagates instead of falling back, while a parameter SSM reports
   as absent is accepted.
   [`resolves configuration in Framework order and preserves empty strings`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/LambdaParametersTest.kt#L18) ·
   [`propagates an SSM access failure instead of applying the optional fallback`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/LambdaParametersTest.kt#L76) ·
   [`accepts an absent parameter reported by SSM`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationReleaseInputsTest.kt#L16).
4. **cloudFormationPackage.** Rendering the same release reproduces the
   template. A new release rotates only the Lambda versions and the REST
   deployment, and version hashes follow the archive bytes. Each stack keeps
   its socket deployment identity. Every function exposes exactly the
   `lambda-environment.json` keys as `NoEcho` parameters, and a secret never
   appears in the template.
   [`rendering the same release reproduces the template`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationTemplateTest.kt#L81) ·
   [`a new release rotates only the Lambda versions and REST deployment`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationTemplateTest.kt#L88) ·
   [`preserves the socket deployment identity for each existing stack`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationTemplateTest.kt#L39) ·
   [`exposes the Lambda environment contract through secret-safe parameters`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationTemplateTest.kt#L125).
5. **Version identity and pruning.** A configuration-only change renames
   only the Lambda version resources. Pruning runs after the stack update
   completes and deletes only unprotected versions outside the window.
   [`changes only Lambda version identities when a resolved value changes`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationReleasePolicyTest.kt#L11) ·
   [`prunes only published versions outside the rollback window and alias targets`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationReleasePolicyTest.kt#L32) ·
   [`prunes only qualified unprotected versions after the stack updates`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CloudFormationReleaseInputsTest.kt#L198).

## Outcome

Coupling releases the server to all three existing stacks by direct
CloudFormation update through the unchanged Gradle release and Actions
workflow. Serverless Framework is gone from the release path and the
repository.

- **Shown.** Releases execute reviewed change sets on all three stacks.
  Recovery through a forward release of a revert on `master` restored
  observed behavior. The sandbox smoke covers authenticated data and socket
  lifecycle. Pruning holds every function at twelve versions. The release
  without Framework tasks is recorded in the Execution Log.
- **Gap.** HTTP availability and socket reconnects during a deployment were
  not compared with an ordinary Framework deployment. Framework release
  durations (41–51 s) are the only baseline, and no disruption report has
  appeared since the cutover.
- **Owner cleanup.** The unused `SERVERLESS_ACCESS_KEY` GitHub secret and the
  `/local/SERVERLESS_ACCESS_KEY` SSM parameter. The old Framework artifacts
  under `serverless/` in each deployment bucket are no longer a recovery path.
  Deleting them is optional.

No follow-up card was opened.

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
- [Actions run 47916699842](https://github.com/robertfmurdock/Coupling/actions/runs/47916699842)
  released `1.1.990` from `bf5629505` with no Framework tasks in the log.
  All three stacks are `UPDATE_COMPLETE` and every `/api/health` endpoint
  returned HTTP 200. The api functions stayed at 12 versions, so steady-state
  pruning removed the version this release displaced. `:e2e:sandboxWebSocketSmoke`
  passed again on this release.
- Build-time check. The three `cloudFormationUpdate` tasks took 1 min 40 s
  with steady-state pruning, against 48–90 s in earlier direct releases. The
  one-time first prune took about 5 min. Both slices changed build logic,
  which invalidated the build cache, so their check phases reran uncached
  (about 12–13 min against about 4 min). Separately, `client:uploadToS3` has
  taken 3–6 min per release since `679bc13f0` (CPL-81), up from 30 s.
  CPL-74 did not cause that.
  [CPL-93](../work_completed/CPL-93-CLIENT_PUBLICATION_VERIFICATION_COST.md) follows it up.
- Closed with the closeout review. The component map and test walkthrough
  trace the delivery commits and the update, parameter, template, and policy
  tests. No in-scope findings remained.
