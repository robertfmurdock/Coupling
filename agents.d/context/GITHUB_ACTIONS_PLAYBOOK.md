# GitHub Actions Playbook

Use this playbook when adding or changing GitHub Actions workflows.

## Core Principle
- Keep workflow YAML thin and declarative.
- Put durable logic in repository-owned automation (`./gradlew` tasks) so it can run locally and in CI.
- Actions selects runners, permissions and GitHub integrations. Follow
  [Build scheduling](GRADLE_PLAYBOOK.md#build-scheduling) when deciding which
  Gradle invocations the workflow needs.

## Design Rules
- Prefer `run: ./gradlew <task>` over multi-line shell scripts in workflow steps.
- Keep GitHub-specific concerns in YAML only:
  - triggers
  - permissions
  - checkout/setup/auth
  - artifact and PR plumbing
- Keep business rules and gating logic in Gradle tasks under version control.
- Avoid embedding non-trivial parsing/branching in workflow shell blocks.
- Make failure conditions explicit and terminal:
  - If a required precondition is missing (for example required repo vars/secrets), fail the step/job with a non-zero exit code.
  - If a declared safety gate fails, fail the step/job with a non-zero exit code.
  - Use `GITHUB_STEP_SUMMARY` for diagnostics, but never as a substitute for failing the run.
- Every step in the `master` build must be a check that is appropriate on
  every build. Run opt-in, pilot or not-yet-adopted checks outside that build
  until they become part of `check` or replace an existing check.
- Never break the `master` build deliberately. To observe CI behavior,
  including forced failures, push to a throwaway branch with a draft PR.
  Close the PR without merging and bring the findings back as normal commits.

## Shared Runner Setup
- A job that runs the full `./gradlew check` prepares its runner with
  `.github/actions/setup-coupling-build`. Add environment the build needs there,
  not in one workflow, so every such job keeps the same hosts, toolchains,
  secrets and build-cache settings.
- The shared action sets `ORG_GRADLE_PROJECT_playwrightInstallSystemDeps` so
  Gradle provisions Chromium and its Linux system dependencies during `check`.
- Pass `gradle-build-cache-push: true` only for jobs whose AWS role can write
  to the remote build cache.

## Artifact Retention
- Set `retention-days` on every `actions/upload-artifact` step according to
  the artifact's contents. This public repository lets any signed-in GitHub
  user download its artifacts.
- Keep artifacts that carry recordings, screenshots, page state or browser
  traces for 10 days, even after sanitization. The `test-output` bundle is
  one example.
- Keep summaries that hold no recordings, such as the `ci-evidence`
  dashboard summary, for 90 days, the repository maximum.

## Configuration Values
- Define each configuration value (limits, thresholds, names) in exactly one place.
- For automation that generates both a plan and a rendered artifact (e.g. prompt templates),
  write the value into the plan file once and substitute it via template placeholders —
  do not duplicate it as a hardcoded literal in the template.
- Hardcoding the same value in both a workflow env var and a prompt/template is a smell:
  one will drift. Push it into the Gradle task that owns that decision.

## Decoupling Goals
- A maintainer should be able to execute core automation locally with equivalent behavior.
- Workflow behavior should be testable by running the same Gradle task graph outside GitHub.
- Repository policy should not depend on GitHub event payload shape unless unavoidable.

## Validation Expectations
- Validate workflow syntax and execution path with `workflow_dispatch`.
- Validate automation logic via Gradle tasks locally first.
- Keep module-scoped validation commands explicit and wrapper-based (`./gradlew ...`).

## Change Reporting
- For workflow changes, report:
  - what moved out of YAML and where
  - which Gradle tasks now own decision logic
  - local command sequence for dry-run verification
