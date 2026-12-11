# CPL-116 — Distinguish duplicate names in contribution pair selection

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 4 hours. Covers confirming
rendered names, choosing a useful qualifier, component-level interaction tests,
implementation and full validation. The main uncertainty is how to make the
qualifier useful visually and through accessibility APIs without exposing more
personal information than the existing visualization requires. Compare the
existing duplicate-name treatment in [CPL-27](../work_completed/CPL-27-viz-player-contribution-balance.md).

## Goal and constraints

Let a person distinguish and select the intended contribution pair when
players share a display name. Preserve selection behavior and make any
qualifier useful to both visual and assistive-technology users. Reuse existing
participant disambiguation where it fits, including its fallback for missing
emails; decide the appropriate presentation in context.

## Feature Flow

Contribution visualization → available pair selections → distinct, understandable
labels and checkbox names → selection changes the displayed data for the intended
pair.

## Plan and acceptance evidence

1. Confirm the rendered pair selector with two distinct players called Alex,
   including individual and paired options as applicable. Establish which
   labels and names collide and compare the existing participation legend and
   table qualifiers. Source inspection suggests a collision; it has not yet
   been confirmed in a rendered accessibility tree.
2. At the owning component boundary, cover distinct names, checked state and
   selecting the intended pair by keyboard or accessible control. Verify the
   visual distinction and missing-email fallback as applicable. Change the
   selector with the smallest reusable disambiguation that meets those needs.
3. Validate relevant existing visualizations and the full suite, then complete
   the normal review and closeout.

## Execution Log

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
