# CPL-112 — Keep a sanitized trace when a shared E2E test fails

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 2 hours. One slice in the
Playwright trace harness, plus a check of WDIO's failure diagnostics for
shared tests. The main uncertainty is whether a Mocha `afterEach` hook
registered at runtime reliably sees each test's final state. CPL-111's first
slice took about an hour, so it is a weak comparison.

**Started:** 2026-12-10 14:47 EST.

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

## Plan and acceptance evidence

1. Split recording from retention, and decide retention in a root
   `afterEach` hook.
   - A deliberate failing assertion in a shared test leaves one sanitized
     archive, with no JWTs and redacted authorization headers.
   - A passing run leaves no archive.
   - `ShareableTraceTest` still passes.
2. Make the same deliberate failure on WDIO and record whether its
   diagnostics bundle covers the shared test.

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
