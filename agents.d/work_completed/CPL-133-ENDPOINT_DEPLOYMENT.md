# CPL-133 — Preview and approve infrastructure updates in GitHub Actions

**Work card protocol: 4**

## Time

**Started:** 2026-12-21 14:10 EST (local clock).

**Initial estimate (2026-12-21; low confidence):** 3 days. Assumes reuse
of the AWS CLI and Gradle deployment patterns. Includes the approval
boundary, IAM review and sandbox verification. Excludes waits for owner
setup and an authorized live change. The main uncertainty is how narrowly
we can scope change set execution across stages.

**Revised remaining-work estimate (2026-12-21; low confidence): 1 day.** Includes dashboard IAM review and live verification. Excludes owner setup and waits for an approved change.

**Completed:** 2026-12-21 about 15:03 EST, when RoB accepted the
verified preview and assigned first-use checks to future changes.
Implementation reached local master at 14:42 and GitHub at about 14:44.
The successful dispatch finished about 15:01. Sources are the local clock,
Git history, GitHub runs and this session.

**Elapsed:** About 53 minutes from the recorded start. **Focused:**
roughly 30–40 minutes including review and setup, with uncertainty around
overlapping owner work and earlier planning. Local builds, owner setup
and GitHub runs accounted for the main waits. Reusing the dashboard
handoff reduced implementation time. The estimates included live
execution work deferred to the changes that first use it.

## Goal and constraints

Let a maintainer update all three [endpoint stacks](../../deploy/endpoints/README.md)
and the two dashboard bootstrap stacks from master in one run without choosing a stage or uploading files.
Preserve the separation from application releases established by
[CPL-124](CPL-124-PUBLIC_ENDPOINT_INFRASTRUCTURE.md).
Keep import and recovery manual. Leave CouplingDeploy unchanged.

## Feature flow

1. A maintainer starts the workflow on master with no stage input.
   Default to all five. Allow either group for recovery. Gradle pairs each existing stack with its own template from the same
   commit. Never use import manifests for updates.
2. Preview all selected stacks before any execution. Show one
   summary with the commit, each stack, its UPDATE change set ARN and
   property changes or confirmed no changes. Block the whole run on
   preview errors, removals or replacements. If all selected stacks are unchanged,
   finish successfully without requesting approval.
3. One approval covers the combined preview. Dispatch changed endpoint stacks
   independently alongside the dashboard administrator job. Apply dashboard
   core before GitHub OIDC and revalidate their contracts. Each job checks its own target and reviewed ARN, applies
   that change set and verifies IDs, settings and routes. Never regenerate
   a plan after approval. The [environments](../context/ARCHITECTURE_CANONICAL.md#build-and-deployment)
   are independent configurations of the same release.
4. A stale plan or execution failure fails that job and the overall run.
   Let other jobs finish independently. Report each outcome for recovery
   or a fresh preview. Keep previous templates for reviewed rollback.

## Outcome

The [manual dispatch](../../.github/workflows/deploy-infrastructure.yml)
defaults to all five stacks. The owner provisioned the access stack.
The [live preview](https://github.com/robertfmurdock/Coupling/actions/runs/50885846638)
confirmed no changes on every stack, archived the prior templates and
skipped both execution paths. Routine releases and application behavior
are unchanged in either feature flag state.

RoB accepted this boundary. The [first-use checklist](../../deploy/endpoints/README.md#first-live-update-for-each-execution-role)
belongs to the next real change for each role. Live denial of an alternate
caller or ref, rejection, combined approval, concurrency, execution,
post-update checks and recovery remain unproven.

## Execution log

- 2026-12-21. The [build cache workflow](../../.github/workflows/deploy-gradle-build-cache.yml)
  demonstrates manual dispatch. The dashboard job in [Build](../../.github/workflows/main.yml)
  uses a dedicated role. Its environment has only branch protection.
  Configure [required reviewers](https://docs.github.com/en/actions/reference/workflows-and-actions/deployments-and-environments)
  separately for endpoint execution.
- 2026-12-21. [AWS trust conditions](https://docs.aws.amazon.com/IAM/latest/UserGuide/reference_policies_iam-condition-keys.html)
  include ref and job_workflow_ref. The latter identifies the
  [reusable workflow](https://docs.github.com/en/actions/reference/security/oidc).
  Verify the calling workflow path before requesting credentials in the
  trusted job. Keep the existing application release trust unchanged.
- 2026-12-21. RoB chose to allow the dispatching maintainer to
  approve after reviewing all three previews. Separate GitHub environments
  isolate both OIDC subjects from ordinary branch trust. Existing stacks
  have no service role. IAM pins their full IDs and the change set prefix.
  Gradle rechecks the exact ARN and rejects an attached service role.
  The [workflow](../../.github/workflows/infrastructure-update.yml) uses separate
  runners for preview and each approved job to isolate credentials.
- 2026-12-21. Local CLI fixtures cover independent failures and no-ops.
  Workflow and IAM checks were static, including read-only AWS validation.
  Live OIDC issuance, reviewer behavior, provider permissions, rollback
  and the end-to-end rollout remain unverified.
- 2026-12-21. RoB expanded the default to all infrastructure and approved
  a separate administrator role for existing dashboard stacks. This revises
  the [CPL-40](CPL-40-ZE_GREAT_TEAM_DASHBOARD_CONSUMER_BOOTSTRAP_ENABLEMENT.md)
  execution decision for reviewed UPDATEs only. The package handoff matches
  both deployed contracts. Preserve deployed parameters and check the core
  outputs consumed by the adapter. The shared preview role and two execution
  roles use distinct trust conditions. Live permissions and the combined
  approval still need owner verification.
- 2026-12-21. The [first dispatch](https://github.com/robertfmurdock/Coupling/actions/runs/50883702870)
  stopped at OIDC before provisioning. This demonstrated the missing role
  failure only. GitHub readback confirmed master-only environments and a
  required execution reviewer with self-review allowed and bypass disabled.
  RoB applied the reviewed access change set. Readback matched the three
  trust and inline policies with no extra attached policies. The subsequent
  dispatch authenticated and CloudFormation confirmed five empty updates.

## Closeout review

Reviewed the combined change from c314a1530 through 9ce5f9fb4 for
workflow and IAM scope, ownership, Kotlin design, Gradle best practices
and test assertions. No further implementation changes were needed.
The runbook now separates verified behavior from first-use checks.

1. The [preview job](../../.github/workflows/infrastructure-update.yml)
   checks the caller and scope before assuming the preview role from
   [access.yaml](../../deploy/endpoints/access.yaml). The live run exercised
   the default scope. Local workflow probes checked narrower selections,
   caller mismatch and missing or rejected approvals.
2. [Endpoint tasks](../../deploy/endpoints/build.gradle.kts) select the
   three templates. [Dashboard tasks](../../deploy/dashboard/build.gradle.kts)
   consume the existing parameter-preserving generators through their
   output providers. [StackUpdates](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/StackUpdates.kt)
   shares UPDATE creation, no-change classification, property review and
   identity checks. Live operations stay uncached.
3. [EndpointDeploymentTest](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/EndpointDeploymentTest.kt)
   checks template selection, mixed and empty plans, unsafe modifications,
   stale targets and unexpected service roles. The independent-results
   fixture checks the exact executed ARNs and health checks after a
   simulated sibling failure. Matrix scheduling is verified by inspection.
4. The [dashboard job](../../.github/workflows/dashboard-bootstrap-update.yml)
   uses its own administrator role and runs contract verification after
   apply. [DashboardBootstrapTest](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/DashboardBootstrapTest.kt)
   checks template and parameter handoff, ordered execution and stopping
   before OIDC after core failure or a changed execution role.

## Retro

The five-stack preview answered a useful operational question immediately.
Both groups were current. I initially proposed keeping the card open for
an update nobody needed. Assigning verification to the first change that
uses each role makes the gap visible at the decision to approve it.
The highest remaining risk is the dashboard role's ability to change
application IAM policies. Review those changes explicitly on first use.
