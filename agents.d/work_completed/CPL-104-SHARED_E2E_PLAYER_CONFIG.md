# CPL-104 — Move the player configuration E2E tests into shared tests

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 1 day. Covers 12 cases in
`PlayerConfigPageE2ETest` and its nested contexts. This is the first ordinary
page batch, so most of the time should go into adapter operations both
runners will reuse. CPL-103's first batch moved four cases in under two hours
by reusing the pilot's adapters, so it is a weak comparison.

**Started:** 2026-12-10 12:26 EST.

**Completed:** 2026-12-10 12:59 EST, when the batch was pushed to `master`
(from the push output). The closeout write-up followed in about 15 minutes.

**Elapsed:** about 35 minutes to integration, or about 50 minutes including
closeout. There were no substantial gaps.

**Focused:** about 50 minutes, most of it spent waiting on the four E2E runs
and the fault runs. The 1-day estimate was far too high. The pilot's adapter
pattern, the existing sign-in and disposable-party helpers, and a page with
stable element IDs left little to design. The browser runs took most of the
time.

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
through the WDIO adapter. `./gradlew :e2e:playwrightRun` runs the same test
bodies through the Playwright adapter. In both, the test body calls
`PlayerConfigBrowser` actions and asserts on a `PlayerConfigView` or a
`Departure`. Fixtures go through the SDK in disposable parties.

## Outcome

All 12 player configuration scenarios now live in
`src/sharedE2eTest`. WDIO runs them in `check`, and Playwright runs them
opt-in. Shared registration held up on an ordinary page. It used eight
adapter operations, reused more than they grew, and every wait is stated.
The page-sized adapter pattern and dialog recording are now in
[shared E2E tests](../context/TESTING_BROWSER.md#shared-e2e-tests-and-the-playwright-pilot).
The remaining batches are CPL-105 to CPL-108.

## Closeout Review

### Component map

Test body (Testmints template) → `PlayerConfigBrowser` adapter → browser
runner → Client page. Data comes back as a `PlayerConfigView` or a
`Departure`. Fixtures go through the SDK.

- **Introduced:**
  [`PlayerConfigPageE2ETest`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PlayerConfigPageE2ETest.kt)
  holds the 12 scenarios. `partyConfiguredAs` combines a runner's adapter with
  a disposable party, and `PlayerConfigContext` saves the fixture players
  through the SDK.
- **Introduced:**
  [`PlayerConfigBrowser`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PlayerConfigBrowser.kt)
  is the contract for the user actions and the timeout constants. It also
  holds `readPlayerConfig`, the DOM snapshot both runners execute, which
  turns into a `PlayerConfigView`.
- **Introduced:** the
  [WDIO adapter](../../e2e/src/jsE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/WdioPlayerConfig.kt)
  enters through `withSignedInE2eTest` and reuses `ConfigForm` and
  `PartyCard`. The
  [Playwright adapter](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightPlayerConfig.kt)
  enters through `withAuthenticatedPage`. Each registers one dialog listener
  per test that accepts and records every dialog. `Departure` returns the
  messages recorded since the click.
- **Extracted:**
  [`waitUntil`](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightWaits.kt)
  moved out of the touch drag adapter, and both Playwright adapters use it.
- **Reused:** `withDisposableParty` and `sdk()` from browserTestSupport, plus
  the SDK's `PartyPlayersDetailsQuery`.
- **Removed:** the WDIO originals, `PlayerContext`, the `PlayerConfigPage`
  object and the e2e `partyPlayerListQuery`. Each had no remaining users.
  `PlayerCard` and `PlayerRoster` moved to `PlayerRoster.kt` for the remaining
  WDIO tests.

### Test walkthrough

What a contributor learns from these tests is whether a player's edits on
the configuration page are saved, and whether the page protects unsaved
edits.
- `newPlayerWillAlwaysBeUnique` saves three names from the new-player form.
  The SDK then lists three separate players, which shows that each save
  creates a new player instead of overwriting the last.
- `whenNameIsChangedWillGetAlertOnLeaving` and
  `whenNothingHasChangedWillNotAlertOnLeaving` compare a `Departure` that
  includes the dialog list. One gets the unsaved-data prompt, the other none,
  and both end on the current pairs page. The always-armed prompt fault fails
  the no-alert case on both runners.
- `whenNameIsChangedThenSaveWillNotGetAlertOnLeaving` and
  `savingWithNoNameWillShowDefaultName` pair a departure without a dialog
  with the value re-read from the page. This shows the save persisted and
  cleared the unsaved state. An empty name is shown as `Unknown`.
- `whenRetireIsClickedWillAlertAndOnAcceptRedirect` asserts the confirmation
  text and the redirect to the current pairs page.
- `willRememberBadgeSelection`, `adjectiveAndNounCanBeSaved` and
  `willShowAllPlayers` read back the badge, the call sign and the roster from
  the page snapshot.
- `whenPartyDoesNotHaveBadgingEnabledWillNotShowBadgeSelector` asserts that
  the snapshot finds no badge options. The always-render fault fails it on
  both runners with `[Default, Alternate]`.
- `playerAttributesCanBeSeen` shows that a retired player's page still shows
  their name. `willSuggestCallSign` shows that a new player starts with a
  non-blank adjective and noun.

### Whole-change refactor pass

- **What ran:** I reviewed the whole diff from the start commit to `HEAD`
  against `$testmints` and the shared E2E guidance.
- **Fixed:** I renamed the shared contract file from `PlayerConfigView.kt` to
  `PlayerConfigBrowser.kt` so it's easy to find, and moved the call-sign
  template next to the other templates.
- **Fields check:** every `PlayerConfigView` field is asserted by at least
  one case.
- **Known departures:** two verify blocks assert a pair, one structural value
  covering two observations of a single departure. The WDIO adapter's
  space-then-clear step for an empty name is a documented runner workaround.
  No reviewer subagent ran; the change touches only test code.

## Execution Log

- All 12 cases moved in one commit, and the WDIO originals were deleted with
  them. The WDIO run in `check` stays at 67 cases. The opt-in Playwright run
  went from 11 to 23 cases, and all of them pass.
  [Shared tests](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PlayerConfigPageE2ETest.kt) ·
  [Shared adapter contract](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PlayerConfigBrowser.kt)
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
