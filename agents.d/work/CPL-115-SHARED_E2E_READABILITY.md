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

## Plan and acceptance evidence

1. Compare representative shared player and party configuration scenarios and
   their helpers with the pre-sharing tests from CPL-104 and CPL-105. Identify
   concrete cases where the old domain vocabulary or the current direct control
   calls make the intent clearer. Include setup, waits and assertions in the
   comparison; record cases deliberately left as they are.
2. Make small behavior-preserving changes where the comparison demonstrates a
   clearer expression. Keep meaningful user actions and assertions visible;
   retain existing coverage and verify affected scenarios with both runners.
   [CPL-114](CPL-114-PARTY_LINK_ACCESSIBLE_NAMES.md) owns the party-link
   accessible-name improvement and is not a prerequisite for this review.
3. Review the resulting tests with the testing guidance and `$testmints`. Update
   the authoritative browser-testing guidance only if the examples establish a
   useful general principle. Run the full check and complete the normal closeout
   review. A finding that no additional helper improves a case is acceptable.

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

## Closeout review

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
