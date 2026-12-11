# CPL-110 — Make Playwright the E2E runner in `check`

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 3 days. This covers
switching the shared E2E suite from WDIO to Playwright in `check` and CI, and
retiring WDIO's E2E path. It assumes the CI step verified on
[#3519](https://github.com/robertfmurdock/Coupling/pull/3519) still works and
that the dashboard and JSONL logging need only modest changes for Playwright
results. The largest uncertainty is matching the E2E test-log lifecycle that
`validateTestJsonl` and the dashboard expect.

**Revised remaining-work estimate (2026-12-11):** 2 hours. Keep WDIO available
on demand and switch the default suite in one slice. Local validation can
establish runner and report parity. Hosted verification depends on an
authorized draft PR.

**Started:** 2026-12-11, approximately 4:15 p.m. Eastern.

**Completed:** 2026-12-11, approximately 4:35 p.m. Eastern, at hosted
verification and local closeout. **Elapsed:** about 20 minutes.
**Focused:** about 15 minutes, estimated from the two work periods and CI wait.

## Prerequisite

Every application E2E scenario is shared by both runners. Runner-specific
adapters and harness tests live in their respective source sets.

## Goal and constraints

Playwright runs the shared suite in ordinary `check` locally and in CI.
Contributors can request WDIO with `./gradlew :e2e:e2eRun`, including the real
WebDriver diagnostics fixture. Keep both runners, the visual evidence task,
and the WebDriver performance task available.

## Feature Flow

A contributor or CI runs `check`. Gradle provisions Chromium and runs the
shared E2E suite through Playwright against the local stack. Gradle records
the results in the dashboard and `test.jsonl`. Playwright retains sanitized
failure traces for CI's 10-day `test-output` artifact.

## Outcome

Playwright runs the shared scenarios in `check` on developer machines and in
GitHub Actions. The explicit WDIO graph selects the WDIO suite and real
WebDriver diagnostics. Both runners cover the same 64 shared scenarios.

## Execution Log

- 2026-12-11. Switched the default suite to Playwright and tied the real
  WebDriver diagnostics fixture to the explicit WDIO run. The shared CI
  setup enables Playwright's Linux dependency installation.
- Compared XML reports by scenario name and multiplicity. Both runners
  cover the same 64 shared scenarios. The remaining cases exercise each
  runner's own harness. Gradle's existing listeners emit Playwright
  lifecycle and identity events, and result collection copies Playwright
  XML and traces into the existing artifact tree.
- WDIO still forwards browser command telemetry into JSONL on demand.
  Playwright's JSONL covers the test lifecycle. The dashboard scans local
  XML files on disk, so reports from earlier WDIO runs can still contribute
  to a local summary.
- The local history validator found 12 attribution violations on four WDIO
  command records from before the cutover. The current Playwright run's
  JSONL passed strict validation.
- A repeated default run caught a Chromium warning in
  `whenTwoPlayersAreEnabledSpinWillYieldOnePairAndSavingPersistsThePair`:
  the WebSocket closed before its connection was established. The scenario
  failed through the browser log policy and retained a trace.
- The trace timestamps place the warning after the Save click navigates away
  from the draft. The spin-and-save and card-actions scenarios now wait for the
  draft's viewer count before saving. Both use disposable parties with one
  viewer. The shared tests still verify the assigned players and pins after
  saving, and the browser warning policy still applies.
- The [hosted probe](https://github.com/robertfmurdock/Coupling/actions/runs/48879505552)
  installed Chromium dependencies and found only the intended assertion failure.
  The `ci-evidence` summary counted it once. The 10-day `test-output` artifact
  contained the failing XML, matching JSONL start and failed end events, and
  the readable trace archive named in the job log. The
  [draft PR](https://github.com/robertfmurdock/Coupling/pull/3526) was closed
  without merging the intentional failure.

## Closeout Review

- **Trigger → task graph.** The cutover changed [E2E task wiring](../../e2e/build.gradle.kts)
  in place. Ordinary `check` uses the existing Playwright plugin lifecycle,
  and `e2eRun` now owns the real WebDriver diagnostics fixture. The visual
  evidence and WebDriver performance tasks retain their separate entry points.
- **Runner → scenarios.** Both runners compile the same scenario bodies. In
  [the shared spin tests](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PrepareToSpinPageE2ETest.kt),
  the viewer count establishes draft connection readiness before Save. The
  two-player case checks the pair and remaining roster after navigation. The
  card-actions case reopens the saved page and checks both pairs and the moved pin.
- **Failure → evidence.** The existing [Playwright page fixture](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightAuthenticatedPage.kt)
  retains the trace after a failed test. The existing
  [trace test](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/ShareableTraceTest.kt)
  checks that the archive keeps page and request evidence and removes credential
  sentinels. The cutover orders the existing report-copy tasks after the selected
  runner when both are in the task graph.
- **Whole-change review.** Reviewed the task graph against Gradle Best Practices
  and the browser scenarios against Testing and Testmints. The runner tasks are
  named by their respective plugins. The dependency edges provision the live
  stack or select the relevant checks, and the report ordering only constrains
  tasks already selected. The two bounded viewer-count waits address the observed
  navigation race without changing application code or weakening log checks.
