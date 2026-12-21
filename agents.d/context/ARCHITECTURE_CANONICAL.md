# Architecture

## Project and Ownership

Multi-module Gradle: Kotlin/JVM and Kotlin/JS, web client and backend services.
See `settings.gradle.kts` for the module include map.

- `client/`: frontend; Vite config at `client/vite/vite.config.mjs`. No server policy in
  the client; treat the server as external and consume its contracts.
- `server/`: backend and GraphQL schema/resolvers.
- `libraries/`: shared code and infrastructure. No app policy in shared code; add
  abstractions only when multi-module demand and stable semantics exist.
- `sdk/`: GraphQL documents and dispatchers. Explicit contract mappings, with no
  silent fallbacks that mask contract drift.
- `cli/`, `e2e/`, `scripts/`, `deploy/`: tooling and operations.

Tests constrain behavior at the affected boundary; deleting a test removes a
constraint without necessarily producing a build failure. See [TESTING.md](TESTING.md).

### Client query boundaries

Load the data a page needs at the page boundary by default. Page components
use `CouplingQuery` to run queries and handle loading and results through the
shared loader. Pass the data and action callbacks that rendering components
need. Those components can still own local UI state and interactions.

Give a section its own query boundary when it has an independent reason to
load, such as a filter that refreshes the section while the surrounding page
stays in place. Keep query and reload wiring at that boundary and pass the
results down to the components that render them.

- [Party List](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/party/PartyListPage.kt)
  loads party details and passes them to `PartyList` for rendering.
- [Contribution Visualization](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/contribution/ContributionVisualizationPage.kt)
  loads party details and the rotation estimate at the page boundary. The
  [visualization section](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/contribution/ContributionVisualization.kt)
  loads its own contribution data when the selected time window changes and
  passes the resulting data to the charts.

## Build and Deployment

All environments run the same application with different normal configuration.
Production serves normal usage; sandbox provides isolated data and integrations
for trying released behavior; prerelease enables incubating features through the
shared `ENABLE_PRERELEASE_FEATURES` flag. These are operating configurations,
not successive deployment gates.

Avoid branching application behavior on environment identity. Prefer universal
configuration settings that apply consistently in every environment. Minimize
feature flags and use the existing prerelease flag for incubating features where
appropriate rather than adding a flag for each feature. Environment-specific
origins, credentials and data namespaces remain ordinary configuration values.

Work cards describe incubating behavior through `ENABLE_PRERELEASE_FEATURES`
being enabled or disabled, and promotion as making that behavior unconditional.
Do not use named environments as feature states, acceptance gates or rollout
steps, or invent environment-specific settings, policies or orchestration for a
feature. Mention an environment name only when needed for an actual resource
address, existing configuration constraint or historical evidence. A flag's
removal does not itself justify new environment-specific behavior.

The [contribution protocol](../../AGENTS.md#contribution-protocol) governs
when to gate user-visible UI changes and when to promote them.

This consistency is critical to trustworthy tests and to local development being
as good a proxy for the released application as possible. Keep concessions to a
minimum: reuse the released application's behavior and execution paths wherever
practical, and make necessary differences explicit so their validation limits
remain visible.

Use the commands and safe delivery protocol in [AGENTS.md](../../AGENTS.md).
Generated build artifacts are not version-controlled; agent entry files are
hand-maintained committed documentation.

CloudFormation packaging belongs to each `:deploy:<stage>` module.
`cloudFormationPackage` renders the Lambda ZIP and template from
`server/deploy/cloudformation.json` and the stage configuration under
`build/deploy/cloudformation`. `cloudFormationUpdate` applies them to the
existing `coupling-server-<stage>` stack. The server Node major comes from
`COUPLING_SERVER_NODE_MAJOR` in the root `.env` for both the deployment
template and the local Express Compose image. The build-tool Node pin in
`.node-version` is independent. The Lambda handlers keep their
`serverless-http` adapter and exported names.

The [manual infrastructure workflow](../../deploy/endpoints/README.md#update-aws-infrastructure)
defaults to all three endpoint stacks and both existing dashboard bootstrap
stacks. One administrator review covers the selected changes. Apply
endpoint updates independently and dashboard core before GitHub OIDC.
Keep initial provisioning manual. Keep these tasks and administrator
credentials out of the application release graph.

### Published release artifacts

Everything a release publishes to `assets.zegreatrob.com` is write-once:
the client (`coupling/<version>/index.html`, `coupling/shared/assets/`) and the
CLI downloads (`coupling-cli/<version>/`). A key is created once and keeps its
bytes forever:

- Publish with a create-only write (`--if-none-match "*"`, or
  `aws s3 cp --no-overwrite` with a SHA-256 checksum for bulk assets). Never
  use `aws s3 sync` or other overwriting uploads.
- A retry with identical bytes reuses the object. Different bytes at a
  published key fail publication and leave the published object unchanged.
  The client publisher also verifies its assets before it writes the index
  that selects them.
- Never delete published objects, including old version prefixes that
  rollbacks rely on.
- Versioned keys hold release-specific files. Content-hashed names under
  `coupling/shared/` hold files that are reused across releases.

Release publishers in `coupling-plugins` (`ClientPublicationTask`,
`CliDownloadPublicationTask`) share `ImmutableS3Objects` for the conditional
put and the byte comparison on conflict. Add any new published artifact
through it. Give the artifact a verification task that `check` runs and that
writes a record of the bytes it verified. Its publication takes that record as
an input and refuses bytes that don't match it. Test publishers against the local AWS CLI substitute
(`FakeAwsCli.kt`); tests never write to S3.

The bucket policy enforces the same contract. It denies non-create-only puts
and all deletes under `coupling/*` and `coupling-cli/*`, and preserves
CloudFront's read grant. The maintainer owns the policy and changes it
through CloudShell. A new published prefix needs its deny resources extended
before it ships. History: [CPL-81](../work_completed/CPL-81-SHARED_IMMUTABLE_CLIENT_ASSETS.md),
[CPL-94](../work_completed/CPL-94-JVM_CLI_DOWNLOAD_ARTIFACT.md).

### Commit subjects and contribution data

Each release uploads digger's current contribution, everything since the
previous version tag, to Coupling. Digger reads the contribution's story ID from
commit messages using the root `digger { storyIdRegex }`:

```text
^\[(?<storyId>CPL-\d+|update-deps|create-pull-request)\]
```

- Card work starts its subject with the card in brackets: `[CPL-94] …`. A bare
  `CPL-94 …` subject, or a card mentioned in the body, is not recorded.
  Work that spins out of a card counts as card work, such as a guidance
  change it prompted, and carries its prefix.
- `[update-deps]` and `[create-pull-request]` are the subject tags of the
  automated dependency-update workflows. They act as story IDs for those
  streams.
- The `^` anchor matters. Digger matches the pattern against the whole message,
  and Dependabot bodies contain bracketed text, such as `dependabot[bot]`
  trailers and Markdown links, that would otherwise be recorded.
- Use one card per commit. A release that carries commits from more than one
  story records them together in one contribution.

Tagger's semver markers (`[major]`, `[minor]`, `[patch]`, `[none]`) are
separate and keep their defaults. Move the pattern to a settings file once
digger supports one
([ze-great-tools#410](https://github.com/robertfmurdock/ze-great-tools/issues/410)).

## GraphQL Locations

Design APIs to be broadly easy to use, discoverable, and informative. Authorized
clients should be able to inspect relevant state and understand operation results
and failures through the API. Expose useful non-secret configuration and status
under appropriate permissions; protect credentials and sensitive information.
Missing inspection capabilities are API design findings, not reasons for SDK
tests to bypass the API.

- Schema: `server/src/jsMain/resources/schema.graphqls`
- Resolvers: `server/src/jsMain/kotlin/`
- SDK documents: `sdk/src/commonMain/graphql/`
- SDK dispatchers: `sdk/src/commonMain/kotlin/`
- Action tests: `server/actionz/src/jsTest/kotlin/`

Use [PLAYBOOK_GRAPHQL.md](PLAYBOOK_GRAPHQL.md) for synchronized changes,
deprecation routing, reference discovery, and validation.

## Integration

Design seams around product concepts and ownership, not local neatness. Identify
contract/invariant/auth assumptions at affected boundaries and revise them when
evidence conflicts. Keep parallel ownership disjoint and integration touchpoints
explicit. Surface conceptual conflicts promptly. For deployment-affecting changes,
consider the integration path, build/deploy ergonomics, and rollback.

### Commands and automatic work

Commands represent work explicitly requested by a user or operator. Keep
automatic work inside the operation that triggers it. For example, `PartyQuery`
calls the party repository's `load()`, and the migration implementation handles
catch-up within that call. Add a maintenance command for an operator workflow
that needs to invoke the work explicitly.

Describe repositories by their domain and operations. Small Kotlin interfaces
support composition within that design.

### Compatibility at boundaries

Keep one canonical domain representation inside Coupling. Translate legacy API
and stored-data formats at the boundary that accepts or emits them; do not carry
obsolete fields and fallback rules through commands, models, and consumers.
Keep supported legacy APIs delegated to the canonical operation, mark them
deprecated, and state the condition for removing them. Preserve existing data
without inventing structure that its stored representation cannot establish.

## Persistence and concurrent writes

Keep ordinary inserts and full-state saves simple. Preserve each accepted
revision where the domain keeps history, and use the last committed save for
current state. Import historical data by stable source identity and use the
source’s recorded order to reconstruct current state within the import’s
ownership. Arrival order can differ from source order.

Tie each write guard, receipt, and recovery mechanism to a concrete invariant
or failure scenario. Examples include unique claims, updates derived from a
prior read, atomic progress and recovery from partial cross-store writes.
Reuse existing identities and transaction boundaries before introducing new
state or caller requirements.

## Observability

Design application observability as a reusable system capability. Prefer ordinary
application logs as the primary evidence for performance, reliability and
correctness investigations, so people with log access can answer routine questions
without a profiler, custom parser or dedicated measurement runner. Improve signals
at the owning application boundary rather than building parallel instrumentation
only for tests or experiments.

Use structured, directly queryable events with stable operation names, meaningful
lifecycle boundaries, correlation, explicit outcomes and numeric elapsed durations
where timing matters, including failures and cancellations. Preserve types and
context through formatting and collection. Reuse existing logging and request
paths; keep volume bounded and exclude secrets and sensitive application data.

Verify what reaches the intended logging destination. Browser console output or
normalized test logs alone do not establish runtime collection coverage. Make
sampling, missing events and unsupported boundaries explicit; missing duration is
not zero, and overlapping command durations are not total request elapsed time.
Run example queries against records emitted through the actual export or sink.
Check the retained field names and types after filtering and serialization.

Use specialized tools for concrete questions logs cannot establish, such as paint
behavior, controlled cache comparisons or actual network bytes. Retain findings
and limitations, and feed reusable signals back into application observability
where useful. New collection infrastructure or maintained tooling needs a concrete
recurring use and clear ownership; follow
[tooling purpose and lifetime](TOOLING_LIFETIME.md).

## Existing Utilities

`agents.d/utilities/` contains reference discovery, safe dead-code deletion, and
Chrome troubleshooting helpers. Read their instructions before use. New repository
automation belongs in Gradle tasks; retaining an existing helper is not a reason
to introduce additional shell automation.
