# CPL-72 — Determine how to replace Serverless Framework for AWS deployments

**Work card protocol: 2**

## Goal and constraints

Choose how Coupling should package and deploy its existing AWS application
without Serverless Framework. Deliver an infrastructure inventory, a tool
decision backed by a rendered candidate, and a migration plan with explicit
cutover and rollback criteria. This card ends at the decision and handoff.
Discovery may use existing AWS resources through read-only calls and generate
templates, packages, and comparisons locally. Creating an AWS change set,
uploading artifacts to AWS, deploying, or creating, modifying, adopting, or
deleting AWS resources belongs to implementation work.

The near-term objective is a drop-in replacement for the AWS deployment path.
Preserve the current Gradle release invocation and CI trigger, checks, asset
publication and versioning, deployment targets, and operator workflow. Keep
deployment responsibilities behind the existing release entry points wherever
practical. Favor preserving existing stack and resource identities so endpoints,
data, and integrations carry forward without coordinated changes by callers.
Use an ordinary current deployment as the baseline for service interruption,
including HTTP availability and WebSocket reconnect behavior. Prefer the
existing AWS roles and permissions. If a one-time permission change appears
necessary, specify the smallest grant and why the existing permissions fall
short, then bring it back for a decision. Defer unrelated improvements. If a
candidate would materially change the workflow or exceed the current deploy's
disruption, quantify the difference and bring that tradeoff back for a decision.

[CPL-70](../work_completed/CPL-70-EXPRESS_WEBSOCKET_LOCAL_RUNNER.md) established
Express + `ws` as a viable local runner and left Serverless Offline as the
default. Promoting Express and retiring the local Framework dependency are
separate from the AWS decision. Keep the existing AWS topology, data ownership,
and application configuration contract as the migration baseline.

## Feature flow

- **Release → package → AWS stack.** The
  [release workflow](../../.github/workflows/main.yml) runs Gradle's release
  path. The [deployment convention](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy.gradle.kts)
  stages the assembled Kotlin/JS executable and configuration, supplies
  release-versioned client and CLI asset URLs, and invokes Framework packaging,
  pruning, and deployment. Map each responsibility to its future owner,
  including version gating, artifact retention, and deployment credentials.
- **HTTP → API Gateway → Lambda.** The
  [service declaration](../../server/serverless.yml) routes the root and proxy
  requests to the existing API handler. Map the gateway, stage, permissions,
  outputs, and endpoint consumers so the migration preserves public routes and
  asset resolution.
- **WebSocket → API Gateway → Lambda → client.** The gateway dispatches
  `$connect`, `$default`, and `$disconnect` to the existing handlers. Connect
  invokes `notifyConnect` asynchronously to deliver initial state. Subsequent
  broadcasts use the API Gateway Management API. Map both invocation
  permissions and the socket endpoint configuration.
- **Configuration and data.** The service declaration combines
  [deployment settings](../../server/deploy), environment inputs, and SSM
  parameters. The [execution policy](../../server/deploy/dynamodb-iam.json)
  scopes access to legacy and target table names. Preserve the effective
  configuration, including DynamoDB prefixes and migration settings, and
  document which existing resources the stack owns and which it references.
  Compare configuration keys, sources, and precedence without recording
  resolved secrets.

## Acceptance evidence

- A resource map ties the packaged CloudFormation template to existing stack
  identities where read access is available. It records logical IDs, physical
  names or endpoint dependencies, and ownership for APIs, Lambda functions,
  IAM, deployment artifacts, and generated resources. It flags any unverified
  deployed state and distinguishes a package comparison from a drift check.
- A dated decision compares direct CloudFormation first, using the repository's
  [build-cache deployment](../../deploy/build-cache) as precedent, with AWS SAM
  as an alternative. Use the rendered resource comparison to judge identifier
  control, WebSocket wiring, artifact packaging, SSM handling, and Gradle/CI
  integration. Explain any need for an additional candidate in terms of a
  concrete gap.
- A candidate template and package manifest account for every material
  difference from the baseline, including generated API deployments,
  execution and invocation permissions, Lambda runtime and handler paths, and
  bundled dependencies. Use redacted evidence. Record which identity and
  replacement claims still require an AWS change set.
- The handoff identifies the exact Gradle and CI entry points to change and the
  first independently releasable implementation slice. Compare the current and
  proposed release task graphs or dry runs to show that the same invocation
  still runs the same checks, publishes matching versioned assets, and deploys
  to the same targets. Account for changes to credentials, artifact retention,
  failure recovery, and any manual steps. Use existing release and service
  evidence to establish normal deploy behavior. Record any gaps that prevent
  a continuity claim and give the implementation slice a way to verify them.
  Define how a future
  authorized deployment will verify HTTP health, an authenticated read and
  write against the intended data namespace, and WebSocket authorization,
  initial state, broadcast, and disconnect. It names the baseline template and
  artifacts needed for recovery, the rollback triggers, and any changes that
  would prevent a safe rollback. Local runner evidence covers application
  behavior and leaves gateway integration and deployed IAM to AWS verification.

## Plan

1. **Inventory the current deployment.** Start with the existing Gradle package
   path and the Framework-generated template. Where existing access permits,
   reconcile the template with read-only stack and resource metadata. Identify
   generated IDs, externally managed routing or endpoint consumers, deployment
   bucket ownership, and version retention. Record inaccessible evidence and
   continue with the repository baseline.
2. **Render and compare a candidate.** Use a temporary experiment outside the
   release path. Test the feasibility of an in-place update of the existing
   stacks first. Mark any unavoidable replacement explicitly, with its effect
   on data, public URLs, open sockets, and recovery. If replacement is
   necessary, bring the resulting cutover decision back for review.
3. **Decide and hand off.** Record the tool choice, findings, and remaining
   evidence gaps. Sequence a reviewable package and template, an authorized
   change set and release-path migration, and retirement of deployment-only
   Framework dependencies after the recovery path is verified. Treat
   unexpected deletion, replacement, or permission expansion in the change
   set as a stop condition. Retain only evidence and artifacts with a clear
   use in implementation.

## Execution log

- CPL-70 established local HTTP and WebSocket parity in the SDK and browser
  suites and measured faster stack startup with Express. The AWS deployment
  path still uses Framework packaging and deployment. This card investigates
  that path while CPL-70's local runner result supplies the baseline for
  separate local follow-up.
- Near-term migration objective is continuity for existing releases and their
  consumers. Match the disruption of an ordinary deployment, prefer existing
  AWS permissions, and take discovery as far as local and read-only evidence
  allows.
