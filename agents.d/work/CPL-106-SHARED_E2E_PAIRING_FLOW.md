# CPL-106 — Move the pairing flow E2E tests into shared tests

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 3 days. Covers 18 cases:
`PairAssignmentsPageE2ETest` (10), `PrepareToSpinPageE2ETest` (6) and
`HistoryPageE2ETest` (2). This is the busiest part of the app.
- The spin confirmation dialog, which WDIO dismisses in teardown, needs
  explicit handling in Playwright.
- The pages now hold a live WebSocket connection, so live updates can race
  with assertions.
- The card-action cases depend on role-based menu queries.

**Started:** 2026-12-11 12:10 EST (approximate).

## Goal and constraints

Move these cases to `src/sharedE2eTest`, following
[shared E2E tests](../context/TESTING_BROWSER.md#shared-e2e-tests-and-the-playwright-pilot),
and delete the WDIO originals in the same commit. WDIO keeps running every
case in `check`. Playwright runs them opt-in. Reuse the pair-assignment view
and touch operations from
[`TouchDragDropE2ETest`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/TouchDragDropE2ETest.kt)
where they fit. Each test must handle dialogs explicitly rather than relying
on teardown to dismiss them.

## Feature Flow

A contributor runs `check`. The prepare-to-spin, pair assignment and history
scenarios run once through the WDIO adapter.
`./gradlew :e2e:playwrightRun` runs the same test bodies through Playwright.

## Plan and acceptance evidence

1. Apply the same reversible fault on both runners for the spin result, a
   saved-and-reloaded assignment and a dialog outcome.
2. Review the whole change and close the card.

## Execution Log

- Moved the two history cases to shared tests, retaining the WDIO scenarios and
  adding Playwright coverage. Deletion now checks the confirmation and the
  surviving assignment ID. The remaining page migrations and cross-runner fault
  checks are still needed.
- Moved the six prepare-to-spin cases. Their disposable parties make each spin
  independent; the shared tests suppress perpetual CSS animation so Playwright
  can click moving controls, while checking the rendered results and dialogs.
- Moved the ten current-pairs scenarios, including roster, call signs and
  navigation. The animation workaround is shared with prepare-to-spin.
