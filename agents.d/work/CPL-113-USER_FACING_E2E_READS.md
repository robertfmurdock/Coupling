# CPL-113 — Read shared E2E pages through user-facing queries

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 3 days. Covers reviewing the
shared E2E reads, improving the authoritative guidance, and migrating useful
slices of existing tests across WDIO and Playwright. This assumes both runners
can expose the needed queries without substantial wrapper work. The largest
uncertainties are semantic parity between runners, meaningful scoping and
visibility, and how many structured reads actually need a snapshot. Compare
with CPL-104 and CPL-105's shared-browser and readability work; their timing
included different scopes and environment waits.

**Started:** 2026-12-10 18:11 EST.

## Goal and constraints

Make shared E2E tests easier to read and more trustworthy by reducing custom
logic between an assertion and the browser. Prefer observations a user can
perceive: accessible roles and names, labels, visible text, and control values.
Keep the shared test body and both runners working until the Playwright cutover
in CPL-110. Preserve the behaviors currently asserted and avoid adding a
parallel page-object layer or speculative browser API.

Keep test code as straightforward and non-branching as practical. Delegate
lookup, visibility and retry semantics to established runner capabilities when
they meet the contract; translate through small generic adapter operations only
where a shared test needs them. Raw DOM evaluation can remain for a concrete
need such as a structured bulk read or geometry that user-facing queries cannot
express suitably. State why at the call site or in the owning guidance when it
is not evident. Do not replace a single cheap snapshot with many browser round
trips without considering the cost and evidence.

## Feature Flow

A contributor reads a shared scenario and sees the user's action and the
observable result. The scenario asks the shared browser for the needed generic
query; the WDIO or Playwright adapter delegates to its runner, and the result
comes from the rendered page. `check` runs the scenario through WDIO today;
`:e2e:playwrightRun` exercises the same scenario through Playwright. After
CPL-110, the remaining runner retains the same behavioral evidence.

## Plan and acceptance evidence

1. Inventory shared test reads and waits, starting with CPL-107. Identify
   visible text, roles, labels, values and scoped collections that can use
   existing capabilities; note snapshots that have a concrete reason to remain.
   The new all-contributions empty-state DOM scan is a first candidate for the
   existing visible-text wait. Review absent and hidden elements, duplicate text,
   scoped relationships, timeouts and failure messages on both runners.
2. Update [Browser and UI testing](../context/TESTING_BROWSER.md#shared-e2e-tests-and-the-playwright-pilot)
   to prefer user-facing queries and simple, non-branching test logic. Replace
   the blanket direction to use DOM snapshots with the justified-use rule above;
   keep guidance at its authoritative home and aligned with
   [Testing](../context/TESTING.md). State the expected runner semantics rather
   than assuming the two libraries behave identically.
3. Migrate the shared tests in small, independently releasable slices. Add only
   generic query operations needed by real scenarios, with thin translations in
   both adapters. Keep interactions and assertions readable at the call site;
   remove snapshot helpers and runner wiring when their last use disappears.
   Preserve evidence for active and retired participants, summary values,
   visualization data and controls, and statistics, as well as the other shared
   scenarios selected by the inventory. Keep existing smoke tests honest about
   what they observe.
4. For each materially changed observation, establish that it catches a
   plausible missing or hidden result and cannot pass from an unrelated match;
   use a focused reversible fault where the evidence is uncertain. Check bounded
   readiness and timeout behavior where it matters. Run focused scenarios on
   both runners and `./gradlew check` for each slice. Compare relevant test
   durations under similar conditions when changes add substantial browser
   round trips; record measurements and conditions rather than claiming a
   speedup without a baseline.
5. Review the whole change for readability, branch and abstraction count,
   preserved test intent and remaining justified snapshots. Record the inventory
   outcome and any concrete remaining gaps; update the guidance and card if the
   migration or CPL-110 changes the applicable runner boundary.

## Execution Log

- The visualization empty state now uses the existing exact visible-text wait.
  The other visualization with the same message is rendered in an exclusive
  branch. A deliberately absent message failed at the WDIO lookup; both runners
  passed with the expected message. The remaining snapshots include structured
  summaries, participant IDs, statistics, visualization values and control
  options; review each for user-facing alternatives and browser-call cost.
- Playwright's underlying `jsNodePlaywrightTest` supports name filtering with
  wildcard patterns; the `playwrightRun` lifecycle task does not accept `--tests`.
  A bare method name selected no tests, so confirm the focused XML report.
- The contribution-list participant scenario checks visible names distinct from
  email-derived fallback names. It retains a scoped bulk read to assert the exact
  collection, including unexpected extra cards. A missing name failed on both
  runners; the other participant and summary snapshots remain to be reviewed.
- The overview's recent-contribution scenario uses the same visible-name and
  scoped-collection evidence. A missing name failed on both runners.
- The visualization selector scenario likewise checks distinct visible names
  and its complete card collection; its duplicate-name percentage fixture stays
  unchanged. A missing name failed on both runners.
- The new-pin save scenario now waits for its visible name instead of polling
  the whole configuration snapshot. An absent name failed on both runners.
- The new-pin edit scenario waits for the visible name and follows its named
  link, retaining the saved ID as evidence of the destination. A missing link
  failed on both runners.
- The new-party ID test reads the named textbox's current value through both
  runners. The unused ID field was removed from the party configuration snapshot;
  incorrect expected values failed at the assertion on both runners.
- The statistics retirement scenario waits for the active player's heatmap
  cards and asserts the complete visible-name collection. Leaving the retired
  player active produced extra names and failed the assertion in Playwright.
- The saved-pin attribute scenario reads the Name and Icon controls directly.
  The remaining pin snapshot now contains only cards used for navigation and
  deletion. An incorrect icon failed the prior assertion before migration.
- The party basic-information scenario reads the Name and Email controls; Email
  no longer has a snapshot consumer. An incorrect email failed before migration.
- Player configuration navigation no longer takes an automatic snapshot. The
  saved and retired-player name checks read the named input; remaining tests
  explicitly request the roster, badge and call-sign snapshot they need. An
  incorrect retired-player name failed before migration.
- Call-sign save and suggestion scenarios now read the named combobox values;
  the player snapshot no longer collects those fields. An incorrect saved
  adjective failed before migration.
- Player-save readiness now waits for the named roster link rather than polling
  the full configuration view. A missing link failed within the bounded wait on
  both runners, with its name in the failure.
- Default pairing-rule and saved-badge scenarios read the selected option label
  through their named selects. Both runners exercised attribute-backed and
  text-backed option labels; an incorrect default rule failed before migration.
- The party save-and-reload scenario reads its six named controls directly,
  removing the last party-configuration snapshot. An incorrect checked state
  failed on both runners. One focused WDIO scenario on the warm local stack took
  3.725 seconds before and 5.175 seconds after; these single observations do not
  establish typical timing, but show the cost of the additional browser calls.
  One Playwright fault attempt encountered `ERR_NETWORK_IO_SUSPENDED` warnings;
  its rerun reached the intended assertion and the restored scenario passed.
  The first full gate lost its WDIO browser session during pin deletion; later
  tests then reported invalid sessions. No matching recent Chrome crash report
  was found, so the full gate was retried outside the sandbox.
- Visualization smoke scenarios now wait for the named style control to be
  visible and retain the one-call options collection. Missing-control faults
  reached the intended bounded lookup on both runners; an earlier Playwright
  fault attempt hit the overall test timeout before reaching that evidence.
  A full gate encountered an approximately 15-minute interruption during an
  unrelated navigation, causing a test timeout and subsequent failures; it was
  retried once the environment resumed. The retry passed tests but log validation
  picked up two unattributed events from the interrupted run under the reused run
  ID; [CPL-109](CPL-109-PER_INVOCATION_TEST_RUN_ID.md) documents this cache
  behavior and the no-configuration-cache workaround.
- The overview summary keeps one structured read for four related metrics but
  requires both each term and value to be visible. Hiding Contributors passed
  the old read and failed the revised assertion on both runners.
- The participation snapshot retains its scoped table and omission collections,
  filtering hidden entries. A hidden percentage passed the old assertion and
  failed on both runners after the change. The deliberate WDIO failure produced
  malformed JUnit XML from the nested-list message; a restored run regenerated it.
- Statistics bulk reads now count visible report headings and require visible
  party and rotation values. Hiding a report heading passed the old assertion
  and yielded 14 instead of 15 on both runners after the change.
- Badge-disabled coverage now checks the named selector's visibility rather than
  inferring it from an empty option list. Both runners returned true for the
  displayed selector and false for hidden and absent selectors.
- The player preview snapshot requires the preview card itself to be visible.
  Hiding it passed the old assertion but failed on both runners after the change,
  despite the separately visible roster link with the same name.
- The scoped roster collection now excludes hidden cards. Hiding one player
  passed the prior assertion and failed the revised assertion on both runners.
- Party-list assertions retain ID/name matching and require each owned card to
  be visible. The party links share the accessible name “Party Home Page”, so
  the visibility wait uses the card ID; hiding a card failed on both runners.
  WDIO's visibility failure now includes the selector.
