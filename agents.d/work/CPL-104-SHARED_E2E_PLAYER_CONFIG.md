# CPL-104 — Move the player configuration E2E tests into shared tests

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 1 day. Covers 12 cases in
`PlayerConfigPageE2ETest` and its nested contexts. This is the first ordinary
page batch, so most of the time should go into adapter operations both
runners will reuse. CPL-103's first batch moved four cases in under two hours
by reusing the pilot's adapters, so it is a weak comparison.

**Started:** 2026-12-10 12:26 EST.

## Goal and constraints

Move every case in `PlayerConfigPageE2ETest` to `src/sharedE2eTest`, following
[shared E2E tests](../context/TESTING_BROWSER.md#shared-e2e-tests-and-the-playwright-pilot),
and delete the WDIO originals in the same commit. WDIO keeps running every
case in `check`. Playwright runs them opt-in.

This batch tests the shared-registration approach on an ordinary page, as the
[CPL-103 outcome](../work_completed/CPL-103-PLAYWRIGHT_MIGRATION_READINESS.md#outcome)
asked. Record three things:
1. How many adapter operations the batch added and how many it reused.
2. Whether every wait and absence check states its behavior.
3. Whether the shared tests read as clearly as the originals.

If the batch shows that shared registration hides timing or grows faster than
it is reused, update the guidance with the approach later batches should use.

## Feature Flow

A contributor runs `check`. Each player configuration scenario runs once
through the WDIO adapter, with the same setup and assertions as before.
`./gradlew :e2e:playwrightRun` runs the same test bodies through the
Playwright adapter.

## Plan and acceptance evidence

1. Inventory the discovered cases, their fixtures, assertions and the page
   operations they depend on.
2. Move the cases in one or more releasable commits. After each commit, the
   WDIO count in `check` stays the same (an originals-for-shared swap), and
   the Playwright count grows by the cases moved.
3. Where browser behavior could weaken a case, such as an absence check or a
   bounded wait, apply the same reversible fault on both runners.
4. Record the approach evaluation, and update the guidance if it changes.

## Execution Log

- All 12 cases moved in one commit, and the WDIO originals were deleted with
  them. The WDIO run in `check` stays at 67 cases. The opt-in Playwright run
  went from 11 to 23 cases, and all of them pass.
  [Shared tests](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PlayerConfigPageE2ETest.kt) ·
  [Shared adapter contract](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PlayerConfigView.kt)
- Adapter growth. The pilot used one function per test file. A whole page
  needed a `PlayerConfigBrowser` interface with eight operations: two
  navigations, three inputs, save, and two ways to leave the page. Each runner
  implements those eight. The page is read by one shared DOM snapshot script,
  like the pilot's `readAssignedPairs`, so neither runner has its own read
  code. Most operations serve several cases: `goTo` is used in 9 cases and
  `save` in 5. The batch reused `withSignedInE2eTest`, `withAuthenticatedPage`,
  `withDisposableParty`, `sdk()`, `ConfigForm` and `PartyCard`. The
  Playwright bounded wait moved out of the touch adapter so both Playwright
  adapters can use it. The SDK's `PartyPlayersDetailsQuery` replaced the
  e2e-only `partyPlayerListQuery`, which was its last use, so that query was
  removed. `PlayerContext` and the WDIO `PlayerConfigPage` object had no other
  users and were deleted. `PlayerCard` and `PlayerRoster` stay for the
  remaining WDIO tests.
- Waits and absence checks. The interface documents every wait: the page
  title on navigation, six seconds for a saved name to reach the roster, and
  five seconds for the path to change on leaving. Each bounded wait returns
  the current state instead of failing. Both ways of leaving accept and
  record any dialog, so "no alert" is now an explicit `dialogs = []`
  assertion. Before, it depended on how each runner handles a dialog nobody
  listens for, and Playwright dismisses those silently. The retire case now
  also asserts the confirmation text. Two reversible faults failed on both
  runners with the same difference: always rendering the badge selector, and
  always arming the unsaved-data prompt. Playwright also flagged the
  always-armed prompt in the save and retire cases. A separate WDIO check
  showed that its space-then-clear step for an empty name is needed. Without
  it, the name stays unchanged, the save wait times out quietly, and the
  shared assertion reports `Morgan` instead of `Unknown`.
- Readability. The shared tests name the user's action (`enterName`,
  `leaveThroughPartyCard`) and use readable fixtures in disposable parties.
  The originals called locators and Testing Library directly, used random
  IDs and left their parties behind. Two save-then-leave cases now verify a
  (departure, re-read value) pair instead of making two separate assertions.
- Runner difference: Playwright's `fill("")` saves an empty name, while WDIO
  saves a blank one. Both render as `Unknown`.
- Approach evaluation: registration did not hide timing, and the operations
  were reused more than they grew. The guidance now covers page-sized
  adapters and dialog recording.
