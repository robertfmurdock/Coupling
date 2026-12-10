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

## Prerequisite

All application E2E scenarios must be in `src/sharedE2eTest` with no WDIO
originals left (CPL-104 to CPL-108). Switching earlier would drop the
coverage that only WDIO runs. The card is unblocked when `src/jsE2eTest`
contains only WDIO adapters and harness code.

## Goal and constraints

Playwright runs the whole E2E suite in ordinary `check`, locally and in CI,
and WDIO stops running it. Switch in one releasable step: never run both
suites as standing gates, and never leave any case unrun by either.
Following the
[shared E2E guidance](../context/TESTING_BROWSER.md#shared-e2e-tests-and-the-playwright-pilot),
remove the WDIO adapters with the switch.

`captureVisualEvidence` uses the WDIO plugin's runner, and
`measureWelcomePerformance` drives WebDriver directly. Each needs its own
replacement decision. The WDIO plugin, libraries and Chrome provisioning stay
for as long as either still depends on them. Removing them belongs to the
slice that removes their last use.

## Feature Flow

A contributor or CI runs `check`. Gradle provisions Chromium and runs the
shared E2E suite through the Playwright adapters against the local stack. A
failure reports the primary failure in Gradle and keeps a sanitized trace,
which CI uploads in the 10-day `test-output` artifact. The dashboard summary
and `test.jsonl` count and attribute Playwright cases the way they did WDIO
cases.

## Plan and acceptance evidence

1. Get `playwrightRun` passing for the whole shared suite. Before cutover it
   isn't a requirement and may have drifted. Then give Playwright test runs
   the per-test lifecycle and identity events that `validateTestJsonl` and
   the dashboard expect, matching `withE2eTestLifecycle`. Verify with a full
   local run and both JSONL validations.
2. In one commit:
   - Add `playwrightRun` to `check`.
   - Restore the CI step from #3519, with system dependencies installed.
   - Remove `e2eRun` from `check`.
   - Delete the WDIO adapters, `withSignedInE2eTest` and `BrowserLogPolicyTest`.

   The Playwright case count in `check` must equal the previous WDIO
   application case count, and the dashboard total must change only by the
   removed WDIO harness cases. Observe one deliberate failure on a draft PR
   before merging.
3. Move `normalizeLog`, which `BrowserLogPolicy` imports from the WDIO
   diagnostics collector, to a home owned by the Playwright policy if the
   collector no longer has another consumer. Update `TESTING_BROWSER.md` and
   the GitHub Actions workflow docs for the new runner, and record which WDIO
   pieces remain and which consumer still needs each one.

## Execution Log
