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

**Completed:** 2026-12-11 12:42 EST (approximate; final acceptance run).
**Elapsed:** approximately 32 minutes, including a roughly 6-minute pause
between sessions. **Focused:** approximately 20 minutes, excluding unattended
validation. The initial estimate was low confidence and substantially longer
than the work observed here.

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

## Outcome and acceptance evidence

All 18 cases run from shared bodies in WDIO and Playwright. The WDIO originals
and their now-unused page objects were removed. Both runners detected the same
temporary faults: omitting a selected player from a spin, discarding a pin move
before save and reload, and bypassing the history deletion confirmation. Each
failed at the corresponding observable assertion; the production faults were
then restored and both suites passed separately. Spin navigation produced no
dialog in these scenarios; the tests assert that explicitly.

Running `check` and `playwrightRun` together caused fixture interference on the
shared test account. Sequential runs passed; the two runners should not be
treated as isolated concurrent suites.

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

## Closeout review

- **Component map:** `check` and `playwrightRun` compile the shared
  [history](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/HistoryPageE2ETest.kt),
  [prepare-to-spin](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PrepareToSpinPageE2ETest.kt),
  and [current-pairs](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PairAssignmentsPageE2ETest.kt)
  scenarios. They reuse the runner-specific `E2eBrowser` adapters and the
  [assignment snapshot](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PairAssignmentsView.kt);
  disposable SDK fixtures provide the server state for each browser flow.
- **Evidence walkthrough:** `spinningWithAllPlayersOnWillGetAllPlayersBack`
  follows selection through spin to rendered assignments;
  `cardActionsSwapPlayersAndMovePinsAndPersistAfterReload` checks edited
  assignments after reload; `pairingCanBeDeleted` checks the confirmation and
  remaining history. The reversible faults above establish that both adapters
  expose those regressions to the same assertions.
- **Whole-change review:** reviewed test intent and phases with Testing and
  Testmints, and ownership and simplification against architecture and code
  style. Shared snapshots and generic adapters retain their existing owners;
  no production changes or additional refactor were needed. Suppressing CSS
  animation in the affected test pages permits real pointer clicks on moving
  controls; these cases do not test the animation itself.
