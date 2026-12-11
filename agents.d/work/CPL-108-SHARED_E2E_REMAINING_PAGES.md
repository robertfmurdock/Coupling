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

## Plan and acceptance evidence

1. Inventory the discovered cases, their fixtures, assertions, downloads and
   which ones are unauthenticated.
2. Move them in releasable commits. The WDIO count in `check` stays the same,
   and the Playwright count grows by the cases moved.
3. Apply the same reversible fault on both runners for the download status
   and the unauthenticated welcome content.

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
