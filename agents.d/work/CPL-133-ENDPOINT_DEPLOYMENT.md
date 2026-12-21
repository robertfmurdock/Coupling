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

## Goal and constraints

Let a maintainer update all three [endpoint stacks](../../deploy/endpoints/README.md)
and the two dashboard bootstrap stacks from master in one run without choosing a stage or uploading files.
Preserve the separation from application releases established by
[CPL-124](../work_completed/CPL-124-PUBLIC_ENDPOINT_INFRASTRUCTURE.md).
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

## Plan

1. After authorized push, the maintainer follows the
   [setup and review instructions](../../deploy/endpoints/README.md#update-aws-infrastructure).
   Verify GitHub protection settings, inspect all three roles and dispatch
   the unchanged master templates. Verify all five no-change results.
2. Check live negative authorization cases and rejection before accepting
   the next owner-approved change. Observe parallel execution, recovery
   evidence and authenticated sandbox live updates. Keep cloud writes
   with the maintainer.

## Acceptance evidence

- Ordinary pushes and pull requests cannot deploy endpoints. Preview
  credentials cannot execute changes or obtain execution credentials.
- Verify another workflow on master, a non-master ref and an unapproved
  job cannot obtain deployment credentials. Check the caller as well as
  the reusable job. A workflow display name alone is insufficient.
- Cover all unchanged, mixed and all changed previews. Confirm one
  approval covers exactly the displayed changes. A bad
  preview in any stage must prevent all execution.
- Check rejection, overlapping runs, stale ARNs and mismatched stacks.
  Verify that no endpoint stage waits for another stage to succeed and that
  one failure cannot cancel sibling jobs. Report all outcomes and any
  untested live path.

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
  the [CPL-40](../work_completed/CPL-40-ZE_GREAT_TEAM_DASHBOARD_CONSUMER_BOOTSTRAP_ENABLEMENT.md)
  execution decision for reviewed UPDATEs only. The package handoff matches
  both deployed contracts. Preserve deployed parameters and check the core
  outputs consumed by the adapter. The shared preview role and two execution
  roles use distinct trust conditions. Live permissions and the combined
  approval still need owner verification.
