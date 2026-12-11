# CPL-116 — Distinguish duplicate names in contribution pair selection

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 4 hours. Covers confirming
rendered names, choosing a useful qualifier, component-level interaction tests,
implementation and full validation. The main uncertainty is how to make the
qualifier useful visually and through accessibility APIs without exposing more
personal information than the existing visualization requires. Compare the
existing duplicate-name treatment in [CPL-27](../work_completed/CPL-27-viz-player-contribution-balance.md).

**Started:** 2026-12-11 approximately 09:30 America/Detroit. The existing
4-hour estimate covers implementation, visual review, and validation.

**Completed:** 2026-12-11 approximately 09:40 America/Detroit; about 10 minutes
elapsed and focused. The existing shared qualifier and capture fixture kept the
work smaller than the initial estimate.

**Reopened and completed:** 2026-12-11 approximately 09:43–09:44
America/Detroit for the work-card guidance follow-up. Total elapsed time was
approximately 15 minutes, including a brief pause; focused time was about 12 minutes.

**Visual evidence:** [Before and after, desktop](https://github.com/robertfmurdock/Coupling/issues/3524).

## Goal and constraints

Let a person distinguish and select the intended contribution pair when
players share a display name. Preserve selection behavior and make any
qualifier useful to both visual and assistive-technology users. Reuse existing
participant disambiguation where it fits, including its fallback for missing
emails; decide the appropriate presentation in context.

## Feature Flow

Client contribution visualization → PairSelector → shared participant labels →
distinct visible pair labels and checkbox names → selected pairs filter the data.

## Outcome and acceptance evidence

The component test covers duplicate singleton and paired options, checked state,
and selecting the intended singleton, including a missing-email fallback. The
participation tests cover the reused qualifier behavior. The desktop capture
shows long duplicate names in page context; spoken screen-reader output was not
directly checked.

## Closeout review

- [PairSelector](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/stats/PairSelector.kt)
  receives the available pairs, renders their qualified names, and returns the
  selected pairs to the visualization's existing filter.
- [ParticipantLabel](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/ParticipantLabel.kt)
  extracts participation's existing duplicate-name rule for both the selector
  and [participation](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/contribution/ContributionParticipation.kt).
  It uses email, or player ID for missing or duplicate emails.
- [duplicateNamesDistinguishSelections](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/stats/PairSelectorTest.kt)
  checks the rendered checkbox names and checked state, then selects the intended
  person and verifies the returned pairs. Previously it failed on the missing
  qualified name. Existing participation tests exercise the reused rule.

Testmints and Testing review confirmed the component owns the interaction and
the regression fails on the intended name. The production design and Modern Web
Guidance review retained native checkboxes and matching visible and accessible
labels; visual review prompted wrapping long names. No other refactor was needed.

## Execution Log

- The rendered component exposed both singleton checkboxes as “Alex”. The
  selector now shares participation's email/ID qualifier rule, and displays
  qualified pair names for duplicate participants. The first visual review
  exposed horizontal expansion with long names; wrapping kept the chart in
  view in the matching 1280 × 900 fixture.

- Follow-up to [CPL-115](../work_completed/CPL-115-SHARED_E2E_READABILITY.md):
  the shared visualization scenarios include two players named Alex. The
  [pair selector](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/stats/PairSelector.kt)
  assigns checkbox labels from `pair.pairName`, which joins player display
  names; [displayName](../../libraries/model/src/commonMain/kotlin/com/zegreatrob/coupling/model/player/Player.kt)
  uses the name or “Unknown”. Distinct singleton pairs for same-named players
  therefore appear to receive the same checkbox name. Existing component tests
  select by `pairName` but do not cover duplicate-name selector options. The
  participation table already qualifies duplicate names; verify actual selector
  behavior before changing it. [CPL-114](../work_completed/CPL-114-PARTY_LINK_ACCESSIBLE_NAMES.md)
  separately owns party-card link names.

- Reopened after closeout at the owner's request: the start timestamp had been
  recorded after implementation rather than committed beforehand. The work-card
  plan and resume steps now put that commit first when substantial work begins.
