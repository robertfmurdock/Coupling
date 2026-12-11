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

## Plan and acceptance evidence

1. Verify the task graphs for ordinary `check` and an explicit WDIO run.
2. Run the full check, compare shared scenario coverage, and verify Playwright
   JSONL, dashboard results, and artifact collection.
3. Update the browser and CI guidance. Verify the hosted CI failure and upload
   path on an authorized draft PR.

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
- Hosted Linux provisioning and failure artifact upload remain unverified.
- The local history validator found 12 attribution violations on four WDIO
  command records from before the cutover. The current Playwright run's
  JSONL passed strict validation.
- A repeated default run caught a Chromium warning in
  `whenTwoPlayersAreEnabledSpinWillYieldOnePairAndSavingPersistsThePair`:
  the WebSocket closed before its connection was established. The scenario
  failed through the browser log policy and retained a trace.
