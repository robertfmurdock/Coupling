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

**Completed:** approximately 2026-12-10 20:33 EST, after the final full gate
and integration of the implementation slices on `master`. **Elapsed:** about
2 hours 20 minutes, including an approximately 15-minute interruption of
unknown cause. **Focused:** approximately 1.5–2 hours, excluding that
interruption and unattended validation. The work took less than the initial
estimate because the existing runner APIs covered the selected queries and
structured bulk reads remained appropriate for several collections.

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

## Outcome and acceptance evidence

Shared scenarios use named controls, visible text and runner waits for the
observations they can express directly. Remaining bulk and geometry reads are
inventoried below. The [browser guidance](../context/TESTING_BROWSER.md#shared-e2e-tests-and-the-playwright-pilot)
records the intended semantics and known runner differences. Focused checks and
reversible faults covered the changed observations; each slice passed the full
gate. The complete Playwright suite and a fresh-ID full gate passed in the
whole-change review. [CPL-114](../work/CPL-114-PARTY_LINK_ACCESSIBLE_NAMES.md) tracks
the separately discovered indistinguishable party-link names.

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
  establish typical timing or isolate the cost of the additional browser calls.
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
  ID; [CPL-109](../work/CPL-109-PER_INVOCATION_TEST_RUN_ID.md) documents this cache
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
- Whole-change review tested a hidden participant plus unrelated matching text:
  both runners rejected the two matches rather than passing. It also found that
  WDIO's accessible-role query reports a zero-size select present while
  Playwright reports it not visible. The existing badge scenario needs absence,
  hidden, and normally displayed states; retain the thin translations and record
  the zero-size difference in the browser guidance.

- Reopened for the maintainer's wrapper review: replace the dynamic Playwright
  visibility call with the typed API already present in JSMints. Filed upstream
  [Playwright form operations](https://github.com/robertfmurdock/jsmints/issues/1413)
  and [WebdriverIO form reads](https://github.com/robertfmurdock/jsmints/issues/1412)
  for the missing typed capabilities.

## Remaining snapshot inventory

- Contribution summaries and participation tables read related label/value or
  header/cell collections together; their assertions now exclude hidden values.
  Participant collections preserve exact membership and the association with
  the contribution or selector, with visible-name waits for readiness.
- Statistics read the party, rotation and complete report/card collections in
  one call. Player configuration retains the preview and ordered roster reads;
  both now require visible cards. Party and pin card reads retain IDs and names
  for navigation and true deletion, where hidden-but-present cards must still
  count. Party links currently share an accessible name, as noted above.
- Visualization smoke tests enumerate all offered options in one call; runner
  visibility and browser-error policy establish only that the control remains
  usable and no error was reported, not that every chart renders correct data.
  The participation scenario carries the detailed visualization evidence.
- Touch drag-and-drop reads grouped player/pin assignments in bulk; its runner
  code also evaluates geometry and touch completion. These observations need
  grouping or geometry and remain until a user-facing query can express them
  without losing the asserted relationships.

## Closeout review

**Component map.** Shared scenarios call the extended
[`E2eBrowser`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/E2eBrowser.kt)
for named inputs, checkboxes, selects and bounded visibility. The existing
[WDIO adapter](../../e2e/src/jsE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/WdioE2eBrowser.kt)
and [Playwright adapter](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightE2eBrowser.kt)
translate those operations to their respective runners. Existing shared bulk
reads remain where they carry grouped identities, multiple related values, or
geometry; the inventory above explains their callers and limits.
The Playwright select visibility read now delegates to JSMints' typed locator
method; the remaining dynamic form calls correspond to the upstream issues in
the execution log.

**Evidence walkthrough.** A contributor can read
[`newPinIsSaved`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PartyAndPinConfigE2ETest.kt)
as a save followed by a visible-name wait, and
`partyEditsAreSavedAndReloaded` checks named controls after reopening. The
[contribution overview](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/ContributionOverviewPageE2ETest.kt)
and [participation](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/ContributionVisualizationPageE2ETest.kt)
scenarios preserve related values and fail the hidden-value faults described in
the log. The [statistics scenarios](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/StatisticsE2ETest.kt)
check visible report and player collections, including a retired-player fault.
The full WDIO gate and complete Playwright suite exercise the same shared bodies;
the logs above distinguish simulated faults from normal passing runs.

**Whole-change review.** Reviewed the entire diff with Testing and the Testmints
skill for phases and sensitivity, and reviewed the adapters for ownership,
runner semantics and unnecessary abstraction. The review exposed the zero-size
runner difference and the shared party-link name, documented above and in
[CPL-114](../work/CPL-114-PARTY_LINK_ACCESSIBLE_NAMES.md). No production UI behavior or
build logic changed. Snapshot visibility checks cover layout and CSS visibility,
not opacity, occlusion or viewport exposure; they are not visual-regression tests.
