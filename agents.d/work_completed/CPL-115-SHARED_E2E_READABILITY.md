# CPL-115 — Improve shared E2E scenario readability

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 1 day. Covers comparing
representative scenarios with their pre-sharing versions, small readability
improvements, guidance if the review yields a reusable principle, and full
validation. The main uncertainty is how many improvements remain worthwhile
after the user-facing read work in [CPL-113](../work_completed/CPL-113-USER_FACING_E2E_READS.md).

**Started:** 2026-12-10 approximately 21:09 EST. The start was recorded after
investigation began rather than in a separate start commit.

**Previous closeout:** approximately 2026-12-10 21:39 EST. **Elapsed:** about 30
minutes, including browser and full-suite waits. **Focused:** approximately
10 minutes. The review was smaller than the initial estimate because existing
shared interactions and guidance already expressed most scenarios clearly.

## Goal and constraints

Make shared E2E scenarios easy to understand as a description of user behavior,
including their setup and assertions. Compare the current tests with the
runner-specific tests they replaced: the original page vocabulary sometimes
made interactions concise, while the shared tests often expose accessible
controls and state more directly. Keep the current expression where it reads
better; do not restore page objects or add helpers merely for uniformity.
Preserve the scenarios' coverage and their execution through both runners.

## Feature Flow

Contributor reads a shared scenario → understands its setup, user actions,
and asserted outcome → follows a helper or runner adapter only when needed to
understand the behavior. WDIO and Playwright execute the same scenario.

**Reopened:** 2026-12-10 21:43 EST. The maintainer pointed out that the
previous review narrowed the goal to representative configuration examples.
Survey all shared scenarios and their helpers before closing.

## Outcome and acceptance evidence

Compared the player, party and pin configuration scenarios with their
pre-sharing versions. Named controls, explicit save waits and dialog observations
remain; individual assertions now pair each named field with its expected value.
The existing guidance covers the resulting principle. Both runners exercised
the affected scenarios, and the full check passed on retry. [CPL-114](../work/CPL-114-PARTY_LINK_ACCESSIBLE_NAMES.md)
continues to own party-link accessible names.

The reopened review surveyed every remaining shared scenario and its relevant
helpers. It named contribution summary metrics and exposed named statistics
and participation snapshot fields in assertions. The shared browser primitives,
bounded waits, participant collections, retired-player fixtures and touch-drag
adapter boundaries remain as they are. Both runners exercised the changed
scenarios and each slice passed the full check.

## Execution Log

- Follow-up to CPL-113: named-control reads improved many assertions, while
  some shared scenarios lost concise page vocabulary or still expose selectors
  and structured reads. Review actual examples rather than assume either style
  is always clearer.
- Compared the pre-sharing player, party and pin configuration tests at
  CPL-104 and CPL-105 with their current shared scenarios. The named controls
  make party edits and call-sign inputs explicit without a page object; the
  roster-link wait names the visible save completion condition. Keep those
  interactions and the navigation/dialog observations as they are. The older
  individual field assertions showed the relationship between each field and
  its expected value more clearly than the shared positional lists; restore
  that expression for party information, pin attributes and call signs.
  The roster list remains a structural comparison because its order and whole
  contents are the contract. Party-card selectors remain for CPL-114.
- The first combined runner invocation passed the changed scenarios in both
  runners, but three unrelated WDIO pair-assignment scenarios failed while
  both runners shared the local stack. A subsequent `./gradlew check` ran
  WDIO alone and timed out in `existingPinAttributesAreShown` after a long
  stall; it did not report an assertion mismatch. The full gate passed on retry.

- Reopened review surveyed contribution list, overview and visualization,
  statistics, retired-player and touch-drag scenarios and their relevant read
  adapters. Participant lists keep exact collection assertions; touch-drag
  expectations name players, pins and open actions and the runner adapters own
  the pointer mechanics. Retired-player setup names the retired players and
  the result names both observed fields. The overview summary instead exposed
  four unlabelled values; name the metrics while preserving the bulk read and
  structural comparison. Statistics and participation likewise converted named
  snapshots to positional lists or triples; keep their named fields visible in
  the assertions while retaining the same expected values and complete lists.

**Completed again:** approximately 2026-12-10 21:50 EST. The reopened review
lasted about 7 minutes, including validation; total elapsed time since the
original start was about 41 minutes. Focused work across both reviews was
approximately 15 minutes.

## Closeout review

**Expanded component map and evidence.** The shared
[overview scenarios](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/ContributionOverviewPageE2ETest.kt)
read the same four visible summary metrics in one browser evaluation, now into
named fields; the empty and latest-five examples compare the complete summary.
The [participation scenario](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/ContributionVisualizationPageE2ETest.kt)
checks headers, percentages and omissions by their snapshot fields; the
[statistics scenarios](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/StatisticsE2ETest.kt)
check named party, rotation, report and player observations. Existing WDIO and
Playwright adapters execute these shared scenarios. Both runners passed each
changed slice, as did the full check.

**Whole-change review.** Revisited the complete code diff with Testing and
Testmints, checking setup, actions, waits and evidence against the scenarios.
The positional values now have names; the overview keeps its single bulk read
and structural equality, while the other named snapshots retain exact list
comparisons. Reviewed all other shared scenarios and their relevant helpers:
no further change was justified. Existing testing guidance already captures
the applicable principle. No production code or build logic changed. The
previous WDIO timeout remains unexplained, but did not recur in the two full
gates after reopening.

## Previous closeout review

**Component map and evidence.** The shared [player](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PlayerConfigPageE2ETest.kt)
and [party and pin](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PartyAndPinConfigE2ETest.kt)
scenarios use the existing shared browser and its WDIO and Playwright adapters.
`adjectiveAndNounCanBeSaved` checks the two saved call-sign controls after
reopening; `partyBasicInformationIsShown` and `existingPinAttributesAreShown`
check each named field against its corresponding fixture value. Both runners
exercised these scenarios. The full check passed on retry as recorded above.

**Whole-change review.** Reviewed the changes with Testing and Testmints for
phase clarity and retained evidence. The field assertions preserve the same
values; the ordered roster remains a whole-collection assertion. No new helper,
production change, or guidance update was justified. CPL-114 retains ownership
of party-link accessible names. The cause of the WDIO timeout remains unknown.
