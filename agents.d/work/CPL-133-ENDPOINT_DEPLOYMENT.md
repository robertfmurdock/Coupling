# CPL-133 — Preview and approve endpoint updates in GitHub Actions

**Work card protocol: 4**

## Time

**Started:** 2026-12-21 14:10 EST (local clock).

**Initial estimate (2026-12-21; low confidence):** 3 days. Assumes reuse
of the AWS CLI and Gradle deployment patterns. Includes the approval
boundary, IAM review and sandbox verification. Excludes waits for owner
setup and an authorized live change. The main uncertainty is how narrowly
we can scope change set execution across stages.

## Goal and constraints

Let a maintainer update all three [endpoint stacks](../../deploy/endpoints/README.md)
from master in one run without choosing a stage or uploading files.
Preserve the separation from application releases established by
[CPL-124](../work_completed/CPL-124-PUBLIC_ENDPOINT_INFRASTRUCTURE.md).
Keep import and recovery manual. Leave CouplingDeploy unchanged.

## Feature flow

1. A maintainer starts the workflow on master with no stage input.
   Gradle pairs each existing stack with its own template from the same
   commit. Never use import manifests for updates.
2. Preview sandbox, prerelease and prod before any execution. Show one
   summary with the commit, each stack, its UPDATE change set ARN and
   property changes or confirmed no changes. Block the whole run on
   preview errors, removals or replacements. If all three are unchanged,
   finish successfully without requesting approval.
3. One approval covers the combined preview. Dispatch changed stacks
   in parallel. Each job checks its own target and reviewed ARN, applies
   that change set and verifies IDs, settings and routes. Never regenerate
   a plan after approval. The [environments](../context/ARCHITECTURE_CANONICAL.md#build-and-deployment)
   are independent configurations of the same release.
4. A stale plan or execution failure fails that job and the overall run.
   Let other jobs finish independently. Report each outcome for recovery
   or a fresh preview. Keep previous templates for reviewed rollback.

## Plan

1. Add a manually dispatched preview using the [workflow conventions](../context/GITHUB_ACTIONS_PLAYBOOK.md).
   Test Gradle decisions with local CLI fixtures. Keep cloud writes with
   the maintainer under the [access rules](../../AGENTS.md#commands-and-constraints).
2. Check in separate least-privilege IAM roles for preview and execution.
   Supply exact CloudShell commands for the maintainer to provision,
   inspect and revoke them. Use short-lived GitHub OIDC sessions without
   IAM user keys. Limit both roles to this repository, refs/heads/master
   and the endpoint workflow. Require the protected GitHub environment
   and reviewer approval for execution. Confirm
   whether the maintainer should be able to approve their own dispatch.
   Document owner setup, permission boundaries and recovery.
3. Exercise the complete rollout with the next owner-approved change.
   Use fixtures for partial failures and stages with no changes.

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
  Verify that no stage waits for another stage to succeed and that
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
