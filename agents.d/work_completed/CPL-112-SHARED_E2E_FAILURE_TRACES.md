# CPL-112 — Keep a sanitized trace when a shared E2E test fails

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 2 hours. One slice in the
Playwright trace harness, plus a check of WDIO's failure diagnostics for
shared tests. The main uncertainty is whether a Mocha `afterEach` hook
registered at runtime reliably sees each test's final state. CPL-111's first
slice took about an hour, so it is a weak comparison.

**Started:** 2026-12-10 14:47 EST.

**Completed:** about 2026-12-10 14:54 EST, when the owner pushed the fix to
`master`. The exact push time was not recorded; it falls between 14:52 and
14:55. The refactor that removed the unused wrapper shipped with the
closeout.

**Elapsed:** about 20 minutes, including closeout.

**Focused:** about 20 minutes. Finding the cause was counted on CPL-111. The
estimate of 2 hours was high, because CPL-111 had already located the gap.

## Goal and constraints

Shared E2E tests on Playwright keep no trace when they fail. CPL-111 found
this, and it was already the case on `master`:
- `withShareableTrace` keeps an archive only when its block throws.
- Testmints catches a shared template's exercise and verify failures inside
  the template wrapper, lets the wrapper return, and throws after it, so
  template teardown always runs (`Setup.runTest`).
- The trace therefore stops cleanly and is thrown away.

Traces stopped covering these cases when CPL-103 moved them into shared
templates.

Decide retention from the test's real outcome. A failing test must leave a
sanitized archive at the configured path, and a passing test must leave none.
Keep the existing sanitization: credential headers, cookies and known tokens
are removed, and the raw recording is always deleted. Check that WDIO's
failure diagnostics cover a failing shared test too.

## Feature Flow

A shared test runs through `withAuthenticatedPage`, which starts this
test's recording on the run's page. Mocha's `afterEach` hook reads the
test's state. If the test failed, the hook stops the recording into staging,
sanitizes it and writes the archive. Otherwise it discards the recording.

## Outcome

A failing Playwright test that goes through `withAuthenticatedPage` keeps a
sanitized trace again, whether it is a shared or a pilot test. Mocha's
`afterEach` decides retention from the test's real state, and the recording
now covers the assertions and the page reset. WDIO's failure bundle already
covered shared tests and needed no change.

## Closeout Review

### Component map

`withAuthenticatedPage` starts a `ShareableTraceRecording` → the test runs,
and Testmints reports its result → the root `afterEach` reads
`currentTest.state` → `finish(failed)` either sanitizes the recording into
the trace directory or discards it.

- **Extracted:** [`ShareableTraceRecording`](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/ShareableTrace.kt) separates
  starting a recording from retaining it. Sanitization is unchanged.
- **Changed in place:** [`withAuthenticatedPage`](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightAuthenticatedPage.kt)
  starts one recording per Mocha test and registers the `afterEach` hook
  with the shared page.
- **Removed:** `withShareableTrace`, whose last production caller went
  away when retention moved to the hook.

### Test walkthrough

- `finishingAFailedRecordingRetainsDiagnosticsWithoutCredentials` shows a
  kept archive has the console marker, the requests and DOM snapshots, but
  none of the secret, header or cookie sentinels.
- `finishingAPassingRecordingLeavesNoArchive` shows a passing recording
  leaves no archive. It fails when retention ignores the outcome.
- `aRetentionFailureLeavesNoArchiveOrStagedRecording` shows that a failed
  write reports the error and leaves no archive or staged recording behind.
- The hook wiring is shown by deliberate failure runs, recorded in the
  Execution Log, because a passing suite cannot contain a failing Mocha
  test.

### Whole-change refactor pass

I reviewed the CPL-111 and CPL-112 diff as one change. It found the
now-unused `withShareableTrace` wrapper. I deleted it and moved its tests
onto the recording API, which also added the passing-recording case. No
reviewer subagent ran.

## Execution Log
- Slice 1. `ShareableTraceRecording` splits starting a recording from
  deciding whether to keep it. `withAuthenticatedPage` starts one recording
  per Mocha test; a test that calls it twice keeps the first recording. A
  root `afterEach` registered with the shared page reads
  `currentTest.state`. If the test failed, it keeps a sanitized archive;
  otherwise it discards the recording. `withShareableTrace` now sits on the
  same recording and behaves as before.
  [Trace recording](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/ShareableTrace.kt) ·
  [Retention hook](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightAuthenticatedPage.kt)
- Evidence:
  - A full passing run of all 25 Playwright cases left no archive.
  - A deliberate failure in `willShowAllPlayers`, run alone so the hook was
    registered during the failing test itself, left one archive. It contains
    no JWT-shaped values, and its one authorization header is `[redacted]`.
    It also has the roster snapshots, the player page request and the closing
    `about:blank` reset, so the recording now spans the assertions and the
    page reset.
  - The same failure among the 12 player configuration cases left exactly one
    archive, and the other 11 passed.
  - `ShareableTraceTest` passes. The Gradle output names the archive path.
- Trade-off: a retention failure inside the hook is printed, not attached to
  the test failure, because Testmints has already reported that failure. A
  hook that throws would also abort the rest of the run.
- WDIO needed no change. The same deliberate failure wrote a diagnostics
  bundle (event JSON and screenshot) for the shared test, including the
  player page URL, because WDIO captures it from a runner-level hook.
- Closeout refactor: the trace tests now use `ShareableTraceRecording`
  directly, and `withShareableTrace` was deleted. The new passing-recording
  test fails when `finish` always keeps the archive. The full Playwright
  suite (26 cases) and `check` pass.
