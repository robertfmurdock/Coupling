# CPL-133 — Preview and approve endpoint updates in GitHub Actions

**Work card protocol: 4**

## Time

**Initial estimate (2026-12-21; low confidence):** 3 days. Assumes reuse
of the AWS CLI and Gradle deployment patterns. Includes the approval
boundary, IAM review and sandbox verification. Excludes waits for owner
setup and an authorized live change. The main uncertainty is how narrowly
we can scope change set execution across stages.

## Goal and constraints

Let a maintainer update one existing [endpoint stack](../../deploy/endpoints/README.md)
from master without uploading files to CloudShell. Preserve the separation
from application releases established by
[CPL-124](CPL-124-PUBLIC_ENDPOINT_INFRASTRUCTURE.md).
Keep import and recovery manual. Leave CouplingDeploy unchanged.

## Feature flow

1. Maintainer runs a dedicated workflow on master and selects sandbox,
   prerelease or prod. Gradle selects the matching versioned template
   and existing stack. Never use an import manifest for an update.
2. A preview job creates an UPDATE change set. Show the commit, stage,
   stack, change set ARN and property changes in the job summary. End
   cleanly on a confirmed empty diff. Fail on other errors, removal or
   replacement of a public resource.
3. A maintainer reviews the preview and approves the protected deployment
   job. Recheck the target and execute only the reviewed ARN. Stop if the
   plan is stale or unavailable. Never regenerate a plan after approval.
4. Report stack status, compare IDs and settings and check the affected
   routes. Leave the previous template available for reviewed rollback.

## Plan

1. Add a manually dispatched preview using the [workflow conventions](../context/GITHUB_ACTIONS_PLAYBOOK.md).
   Test Gradle decisions with local CLI fixtures. Keep cloud writes with
   the maintainer under the [access rules](../../AGENTS.md#commands-and-constraints).
2. Separate preview and execution credentials with GitHub OIDC. Restrict
   the execution environment to master and required reviewers. Confirm
   whether the maintainer should be able to approve their own dispatch.
   Document owner setup, permission boundaries and recovery.
3. Verify in sandbox before extending to the other stages. Use a real,
   owner-approved change for the execution path. No artificial live edit.

## Acceptance evidence

- Ordinary pushes and pull requests cannot deploy endpoints. Preview
  credentials cannot execute changes or obtain execution credentials.
- Prove unchanged, failed, replacement, rejected, stale and wrong-stage
  plans cannot reach execution. Check concurrent requests for one stack.
- Show that approval executes the displayed ARN, preserves physical IDs
  and reports deployment failure or rollback. Compare live routes and
  settings after the sandbox update. Record any untested path.

## Execution log

- 2026-12-21. The [build cache workflow](../../.github/workflows/deploy-gradle-build-cache.yml)
  demonstrates manual dispatch. The dashboard job in [Build](../../.github/workflows/main.yml)
  uses a dedicated role. Its environment has only branch protection.
  Configure [required reviewers](https://docs.github.com/en/actions/reference/workflows-and-actions/deployments-and-environments)
  separately for endpoint execution.
