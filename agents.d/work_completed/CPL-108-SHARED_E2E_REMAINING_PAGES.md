# CPL-108 — Move the remaining page and fixture E2E tests into shared tests

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 1 day. Covers four page
cases and three fixture cases:
- `WelcomeE2ETest`, which is unauthenticated, so it needs an adapter entry
  without sign-in.
- `AboutE2ETest`.
- `UserConfigE2ETest`.
- `ClientLogHistoryE2ETest`, whose client-log export needs Playwright's
  download handling.
- `DisposablePartyTest` (3), which tests the shared fixture helper without
  page operations.

**Started:** 2026-12-11 13:04 EST.
**Completed:** approximately 2026-12-11 13:25 EST, integrated on `master`.
**Elapsed:** approximately 21 minutes. **Focused:** approximately 10–15 minutes, including investigation, validation and review.

## Goal and constraints

Move these cases to `src/sharedE2eTest`, following
[shared E2E tests](../context/TESTING_BROWSER.md#shared-e2e-tests-and-the-playwright-pilot),
and delete the WDIO originals in the same commit. WDIO keeps running every
case in `check`. Playwright runs them opt-in.
- Keep the client-log export assertions, which cover reload persistence and
  the UI download status. Check the downloaded file through each runner's
  download mechanism where its contents are part of the contract.
- WDIO's `BrowserLogPolicyTest` covers WDIO's own log policy and stays until
  cutover.

## Feature Flow

A contributor runs `check`. The welcome, about, user configuration, client
log history and disposable party scenarios run once through the WDIO
adapter. `./gradlew :e2e:playwrightRun` runs the same test bodies through
Playwright.

## Outcome and acceptance evidence

All seven scenarios have one shared body. WDIO runs them in `check` and
Playwright runs them opt-in. The original WDIO tests were removed in their
migration slices. The full isolated runs contained 71 WDIO and 74 Playwright
cases; both passed. The same reversible changes to download status and welcome
button content were detected by each runner and restored. The client-log test
checks the export status; it does not claim to inspect downloaded file contents.

## Closeout review

The contributor invokes `check` or `:e2e:playwrightRun`; each compiles the
[shared test bodies](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/)
with its runner adapter. The existing authenticated adapters retain lifecycle,
identity and diagnostics. The welcome entry adds a clean unauthenticated session:
WDIO clears local storage, while Playwright opens a separate context and reuses
its log and sanitized-trace lifecycle. The generic browser interface carries
visible interactions, input values, origin and DOM reads to these adapters.
Disposable parties keep server fixtures scoped to each scenario.

- [Welcome](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/WelcomeE2ETest.kt)
  exercises the unauthenticated entry and verifies the Auth0 origin.
- [Account pages](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/AccountPagesE2ETest.kt)
  verify the About content and the visible signed-in email field.
- [Client log history](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/ClientLogHistoryE2ETest.kt)
  verifies an emitted event survives reload and export reports a started download.
- [Disposable parties](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/DisposablePartyTest.kt)
  preserve isolation and cleanup on success, failure and cancellation.

The whole-change Testmints and testing review compared the moved bodies with the
originals and restored the email field visibility wait. Architecture and code
style review found the shared browser primitives and runner-owned lifecycle
appropriate; no further refactor was needed. No product or build logic changed.
WDIO and Playwright must run separately against the shared local stack because
WDIO bootstrap deletes test parties. The combined run exposed this interference;
independent runs passed. CPL-110 owns the eventual runner cutover.

## Execution Log

- Moved the three disposable-party fixture scenarios unchanged into the shared
  source set, so each runner exercises isolation and cleanup.
- Moved the About and user configuration route checks to the shared browser
  adapter; removed their now-unused WDIO page objects.
- Moved client-log reload and export-status coverage to the shared adapter.
  Changing the download status caused its assertion to fail in both runners;
  the original status was restored.
- Moved the welcome redirect to an unauthenticated adapter entry. Changing the
  welcome button text made both runners fail to find it; the text was restored.
  Run WDIO and Playwright separately: WDIO bootstrap clears parties and can
  otherwise remove Playwright fixtures during a concurrent run.
- Whole-change review restored the original visible-email-field wait through a
  generic input primitive in both adapters.
