# CPL-111 — Reuse one signed-in Playwright context across the run

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 2 hours. One slice in the
Playwright harness. The main uncertainties are whether listeners clean up
reliably between tests on a reused page, and whether tracing behaves the same
when it starts and stops repeatedly on one context. CPL-104's two slices took
about 1 hour 20 minutes of focused time with similar E2E run waits, so it is a
weak comparison.

**Started:** 2026-12-10 13:43 EST.

**Completed:** about 2026-12-10 14:54 EST, when the owner pushed the slice
to `master`. The exact push time was not recorded; it falls between the last
commit at 14:52 and 14:55.

**Elapsed:** about 1 hour 10 minutes.

**Focused:** about 1 hour. That includes the trace investigation that found
the gap CPL-112 fixed. About 20 minutes of it went to E2E runs and fault
runs. The estimate of 2 hours held up.

## Goal and constraints

Shared E2E cases on Playwright take about twice as long as on WDIO. Timing
the phases on 2026-12-10 showed where the extra time goes:
- About 350ms creates a new context.
- About 800ms loads the app cold at `/` and waits for the Party List.
- Seeding Auth0 takes about 30ms, so saved storage state would not help.

Every `withAuthenticatedPage` call pays both of the first two costs. WDIO
keeps one browser session for the whole run.

The owner accepts browser state shared across tests, because the important
state is on the server and tests already scope it with disposable parties.
Constraints:
- Sign in and run the Auth0 leak check once per run, in the fresh context.
- Keep the per-test browser log policy, dialog handling and sanitized failure
  traces.
- Each test must start from a clean page, with no earlier test's listeners
  and no page activity left over from it.
- Harness tests that need a fresh context, such as the trace and log policy
  tests, keep using `withPlaywrightPage` directly.

## Feature Flow

A contributor runs `./gradlew :e2e:playwrightRun`. The first
`withAuthenticatedPage` opens one JSMints page and keeps it open until
Mocha's `after` hook. That first call checks that the context starts
without an Auth0 cache, seeds it and waits for the Party List. After that,
each test registers its log and dialog listeners, records a trace, runs, and
then removes its listeners and sends the page to `about:blank`.

## Outcome

Playwright signs in once per run and reuses one page. The
`jsNodePlaywrightTest` task went from 37.1s to 16–21s, and a browser case
now costs about the same as on WDIO. Each test keeps its own log policy,
dialog listener and trace. Its listeners are removed and the page is reset
to `about:blank` afterwards. Browser state otherwise carries over between
tests, as the owner accepted. The convention is in
[shared E2E tests](../context/TESTING_BROWSER.md#shared-e2e-tests-and-the-playwright-pilot).

## Closeout Review

### Component map

Shared or pilot test → `withAuthenticatedPage` (per test: log policy,
recording, reset) → the run's signed-in page from `signedInRun` (one
`withPlaywrightPage` call held open until Mocha's `after`) → Client.

- **Changed in place:** [`withAuthenticatedPage`](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightAuthenticatedPage.kt).
  Sign-in and the Auth0 leak check moved into `signIn`, which runs once. Each
  call adds its own listeners and removes them afterwards.
- **Extended:** `BrowserLogPolicy` gained `stop()`.
  [`PlaywrightE2eBrowser`](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightE2eBrowser.kt) removes its dialog
  listener after the test. The
  [touch adapter](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightTouchDragDrop.kt) restores the run's viewport.
- **Introduced:** [`SharedSignedInPageTest`](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/SharedSignedInPageTest.kt)
  guards the isolation contract.
- **Unchanged:** harness tests that need a fresh context still call
  `withPlaywrightPage` directly.

### Test walkthrough

- Every shared and pilot Playwright case passes on the shared page.
- `aLateBrowserWarningFromOneTestDoesNotFailTheNext` shows that the
  `about:blank` reset stops one test's late console warning from failing the
  next one. It fails without the reset.
- `aFinishedTestLeavesTheSharedPageBlankWithoutItsListeners` shows that a
  finished test leaves the page blank and removes its console listener. It
  fails when `stop()` is skipped.

### Whole-change refactor pass

I reviewed the whole diff together with CPL-112, since both changed the
shared-page entry point. The one finding, the unused `withShareableTrace`
wrapper, belonged to CPL-112 and was removed there. No reviewer subagent
ran.

## Execution Log

- Slice 1. `withAuthenticatedPage` now holds one `withPlaywrightPage` call
  open until Mocha's `after` hook and reuses its page:
  - Sign-in, the Auth0 leak check and the Party List wait run once, in the
    fresh context.
  - Each test still gets its own browser log policy, which can now `stop()`.
  - The shared-test dialog listener is removed after each test.
  - The touch adapter restores the run's viewport.

  The `jsNodePlaywrightTest` task took 16.1s and then 21.2s on two
  `--rerun --profile` runs, against the 37.1s baseline. The later run also
  included the two new harness cases. That is about 1.0s per browser case,
  roughly even with WDIO's 75.1s for 67 cases. The per-case times in the
  test reports round to whole seconds, so this compares task time only.
  [Shared page](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightAuthenticatedPage.kt) ·
  [Isolation tests](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/SharedSignedInPageTest.kt)
- Isolation evidence:
  - `aLateBrowserWarningFromOneTestDoesNotFailTheNext` fails with
    `["late warning"]` when the `about:blank` reset is removed.
  - `aFinishedTestLeavesTheSharedPageBlankWithoutItsListeners` fails on the
    listener count (3 instead of 2) when `stop()` is removed, and on the URL
    when the reset is removed.
  - A deliberate failure in `willShowAllPlayers` left the other 11 player
    configuration cases passing.
- Finding, already present on `master`: failing shared tests do not keep a
  trace. The trace directory is configured, but Testmints reports a shared
  template's verify failure only after `withAuthenticatedPage` has returned
  normally, so `withShareableTrace` never sees it. The same deliberate
  failure on `master` also left no archive. Traces stopped covering these
  cases when CPL-103 moved them into shared templates. Acceptance item 2's
  trace check is open until that is resolved.

- The trace check in acceptance item 2 is met through
  [CPL-112](CPL-112-SHARED_E2E_FAILURE_TRACES.md). A deliberate failure on the
  shared page now leaves one sanitized archive, and the other cases still
  pass.
- Closed out on 2026-12-10.
