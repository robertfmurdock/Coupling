# CPL-137 — Show Coupling Gradle work on the team board

**Work card protocol: 4**

## Time

**Initial estimate (2026-12-22):** 1 hour.

Started around 08:38 EST on December 22 from the local clock, including discovery.
Finished around 09:10 EST on master from session and local clock records.
About 32 minutes elapsed and roughly 10 minutes focused. Most of the gap
was waiting for approvals and Kotlin compilation under heavy load. Reusing
the existing panel and plugin kept implementation below the estimate.

## Feature Flow

On a master push the [Build job](../../.github/workflows/main.yml) gives
the existing check and release step a Checks token. The
[root plugin](../../build.gradle.kts), pinned in the
[version catalog](../../gradle/libs.versions.toml), uses the Actions
repository and SHA to report task activity. The [Coupling panel](../../deploy/dashboard/board.yaml)
selects Gradle for progress and keeps the separate test summary.

## Outcome

Reporting is advisory. No release gates or application flag states change.
GitHub permissions apply to the Build job, including PR runs. The workflow
leaves the plugin token empty on PRs and unset for other steps.
Live authorization and rendering await a normal master push and board deployment.

## Execution Log

Opened on master. The ze-great-tools panel already consumes this check format.
Reused its selectors and applied the plugin once without a new task or invocation.

## Closeout Review

The dashboard check produced no request before integration. With a dummy token
and a loopback receiver, the same task created one in-progress Gradle check
for the supplied SHA and updated the returned ID with success and task outcomes.
A second local run showed a running task at ten seconds and its final outcome.
A temporary YAML check caught
the missing selectors before editing and verified both selectors, the artifact,
job permission and single reporting step afterward. The existing
[composition tests](../../deploy/dashboard/compose.test.cjs) cover widget
configuration, not live Checks access.

Gradle and workflow review found no need for additional scheduling or
credential handling. Version calculation and results collection cannot
create competing checks with the workflow settings.

## Retro

The existing panel made this small. The most useful evidence was seeing
the plugin update the same check ID. I spent avoidable time on approval
prompts by combining shell setup with Gradle. Direct wrapper calls and a
temporary local fixture worked for the same test.
