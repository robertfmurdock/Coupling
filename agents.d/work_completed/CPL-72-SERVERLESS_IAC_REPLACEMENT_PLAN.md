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
  [service declaration](https://github.com/robertfmurdock/Coupling/blob/b9e22626b98dd6e752f6ee5a5f69b4c66f5e7389/server/serverless.yml) routes the root and proxy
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
  Define how a future authorized deployment will verify HTTP health, an authenticated read and
  write against the intended data namespace, and WebSocket authorization,
  initial state, broadcast, and disconnect. It names the baseline template and
  artifacts needed for recovery, the rollback triggers, and any changes that
  would prevent a safe rollback. Local runner evidence covers application
  behavior and leaves gateway integration and deployed IAM to AWS verification.

## Outcome

Use direct CloudFormation to update the existing stacks in place. The local
render and AWS inventory establish a plausible drop-in path. Implementation
starts with package-only parity and owns the proposed release dry run, change
set, effective permission and rollback checks, and deployed continuity
verification. Those checks remain pending.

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
- A Gradle `check release` dry run with a non-snapshot version put client asset
  upload ahead of the package, prune, and deploy tasks for sandbox, prod, and
  prerelease. CLI upload and publication were scheduled after the three deploy
  tasks. Preserve intentional task dependencies and distinguish them from the
  observed execution order. CI assumes `CouplingDeploy` on master, while the
  current package path separately retrieves the Framework access key from SSM.
- The connect handler constructs the notification function's physical name
  as `coupling-server-${STAGE}-notifyConnect`. Preserve that name and its
  invocation policy together. The configured public socket hosts are outside
  the service declaration. Trace their mapping using deployed metadata.
- Direct CloudFormation can express the existing logical IDs explicitly. SAM
  generates some IDs from its declarations, so compare its transformed output
  before treating it as an in-place option. See
  [CloudFormation template updates](https://docs.aws.amazon.com/AWSCloudFormation/latest/UserGuide/using-cfn-updating-stacks-get-template.html)
  and [SAM generated resources](https://docs.aws.amazon.com/serverless-application-model/latest/developerguide/sam-specification-generated-resources.html).
- The configured AWS SSO session expired. No packaged baseline was present
  locally. After login is restored, verify the shell identity, inspect the
  existing stack resource lists, and run the package-only Gradle task with
  output kept local. Deployed identities, effective release permissions, and
  live deploy interruption remain unverified.
- **2026-12-02.** SSO access was restored with the existing read-only role.
  Each `coupling-server-{prod,sandbox,prerelease}` stack owns 37 resources
  with the same type counts. The stable resources include the REST API,
  WebSocket API and stage, five Lambda functions and log groups, execution
  role, and deployment bucket and policy. The HTTP and socket custom domains
  for all three deployments map to the corresponding existing API IDs and
  stages. DynamoDB tables and custom domain mappings are outside those stacks.
  `CouplingDeployS3` grants put, get, and list access to the three deployment
  buckets and asset bucket. The release role already has CloudFormation,
  Lambda, API Gateway, and SSM grants. This inspection gives no reason yet to
  request additional permissions. It does not prove the effective permissions
  of the final release procedure.
- The production package-only Gradle task produced a ZIP and an update
  template. Its stable logical IDs match the deployed production stack. The
  downloaded production ZIP contains 17 executable files. The current
  Framework ZIP adds the `ws` wrapper chunk. A locally constructed ZIP from
  the current executable matched the Framework ZIP's 18 file paths and every
  file's bytes. ZIP container bytes may differ. Compute version hashes from
  the actual archive selected for upload.
- Temporary direct CloudFormation candidates rendered from all three
  deployed templates preserved all 37 logical IDs per stack. The experiment
  parameterized the artifact key and Lambda environment strings to keep the
  resolved values out of local candidate files. CloudFormation
  `validate-template` accepted all three and reported `CAPABILITY_NAMED_IAM`.
  That checks the template shape. It cannot establish update behavior. A
  locally translated production SAM variant that converted only the five
  functions also preserved their IDs, but added SAM tags and left the
  other 32 resources expressed as direct CloudFormation. Prefer direct
  CloudFormation for the drop-in migration based on that comparison.
- Recent production stack events show the ordinary release updating five
  functions in place, publishing five retained versions, and rotating the
  REST deployment. The integrations for both gateways target unqualified Lambda
  ARNs. The WebSocket deployment and stage had no changes in the observed
  releases. A next-release production render reproduced that resource churn
  with the actual candidate ZIP hash. Template lint found only inherited
  redundant-dependency and constant-condition warnings. Stack events do not
  establish HTTP availability or WebSocket reconnect behavior during the
  release window. Verify those against service observations when available.
- The same package payload produced byte-identical local ZIPs on retry with
  stable member order, modes, and timestamps. All three next-release templates
  passed lint with the inherited warnings excluded. Each retained 31 identical
  resource definitions and rotated only the five version IDs and the REST
  deployment ID. Read-only S3 metadata confirmed that the objects referenced
  by the three deployed templates still exist. This establishes a recovery
  baseline for the first migration release. Whether an older template can be
  applied after a successful cutover needs separate verification, especially
  where retained Lambda versions and stage deployment references are involved.

- The current Gradle release runs `prune -n=10` before deployment. All 15
  functions had 11 published versions plus `$LATEST`, consistent with
  publishing a new version after pruning. Production's S3 prefix listed
  2,404 deployment prefixes. Treat S3 artifact retention as a separate
  responsibility and preserve rollback artifacts explicitly. The three
  stacks have no configured CloudFormation service role. Reuse the existing
  CI role as the baseline. [Serverless Framework prune documentation](https://www.serverless.com/framework/docs/providers/aws/guide/prune)

## Implementation handoff

Start with an explicit package-only Gradle task that consumes the same server
executable and renders a native CloudFormation template per stack. Keep the
existing release graph in place for this slice. Compare its manifest and
normalized template against Framework output in a focused test. Keep the
deployment bucket, APIs, stages, mappings, function names, permissions, and
all other stable identifiers. Preserve the current REST deployment refresh
and retain prior Lambda versions. Derive release-scoped IDs from stable
release inputs, including any configuration change that requires publishing a
new Lambda version. Use the actual ZIP bytes for `CodeSha256`.

The stable identity anchors in all three stacks are `ApiGatewayRestApi`,
`WebsocketsApi`, `WebsocketsDeploymentStage`, `IamRoleLambdaExecution`,
`NotifyConnectInvocationPolicy`, and `ServerlessDeploymentBucket` with its
policy. The five `*LambdaFunction` resources keep their
`coupling-server-<stage>-<function>` names and retain the existing methods,
routes, integrations, log groups, and permissions. Render the next template
from the deployed definitions and compare by logical ID. The temporary
comparison files are reproducible from the deployed templates and the
package-only baseline.

Carry forward the existing configuration precedence. Stage JSON precedes
environment and SSM for signing, Slack, Discord, and Stripe credentials.
`AUTH0_CLIENT_ID` and the Azure values use stage JSON, then the existing
unscoped SSM names, then the empty fallback. Keep the special ordering for
`WEBSOCKET_HOST`, `PUBLIC_URL`, and `DISCORD_MODE` as declared. The
prototype's `NoEcho` parameters kept values out of the comparison artifact.
Before wiring deployment, verify equivalent fallback and empty-value
behavior without exposing secret values in logs, templates, or command-line
arguments.

Once package parity is established, update the deployment convention behind
the existing `:deploy:<stage>:deploy` tasks. Keep the GitHub Actions
`check release` invocation and compare its task graph and asset ordering
against the baseline. For an authorized cutover, review the change set and
stop on unexpected removal, replacement, or permission expansion. Compare
HTTP availability and WebSocket reconnects to an ordinary release, then run
the authenticated read/write and socket checks above. Retire the deployment
dependency after validating the new path and recovery.

At cutover, use the existing deployment role and buckets and keep both the
last Framework-produced update template and its referenced ZIP available.
Delay destructive pruning until the recovery path has been checked. If the
first deployment fails, confirm stack rollback, verify both gateways, and
keep the previous release path available. For recovery after an otherwise
successful deploy, plan to publish the previous known-good code and
configuration as a new update if directly reapplying the old template would
conflict with retained versions. Verify this procedure before retiring the
Framework deployment path.
