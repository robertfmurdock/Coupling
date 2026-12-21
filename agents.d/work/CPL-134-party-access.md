# CPL-134 — Help people recover when they cannot open a party

**Work card protocol: 4**

## Time

**Initial estimate (2026-12-21, low confidence):** 4 hours.

**Started:** 2026-12-21 at 17:54 EST (local clock).

Assumes existing route results and loading artwork suffice. Allow for
browser checks and design review. The main uncertainty is whether the
client can safely distinguish denial from other failures.

## Goal and constraints

Someone following a party link should know when loading has ended and
what they can do next. Keep party existence, names and membership private.
The [Current Pairs gallery](CPL-131-current-pairs-widget.md) prompted this
work. Review the full party page and the embedded example together before
choosing where the design applies. Dashboard owns failures before the
publisher page opens.

## Feature flow

1. Show the existing dancing cards while the request is pending.
2. On confirmed denial, explain that access is unavailable. Explore a
   variation where the dancers miss a step and come to rest. Decide the
   choreography and copy with RoB. The still frame and text must work alone.
3. Offer a way back to an accessible party list where available. Check
   what a viewer can do in an embedded panel before offering an action.
4. A successful subsequent visit shows current data. Clear previous
   party details immediately when access is lost.

## Acceptance evidence

- Capture loading, denial, recovery and reduced motion in the affected
  surfaces. Verify the message and recovery action with keyboard navigation.
- Compare missing or ambiguous results, transport errors and an authorized
  empty party. Keep ambiguous failures neutral. A null result alone cannot
  establish denial. Check that unrelated missing routes are unchanged.
- With `ENABLE_PRERELEASE_FEATURES` off preserve the current fallback.
  With it on review the new failure state before requesting promotion.

## Plan

1. Record and commit the start time. Trace a party link through
   `CouplingQueryLoadState` and its shared `notFoundContent` fallback.
   Compare the available signals with the widget’s “Pairs unavailable”.
2. Review a still and a motion study in context. Agree on the affected
   surfaces and recovery action before implementing.
3. Test the selected state transitions, implement behind the flag and
   capture the comparisons. Seek owner approval before promotion.

## Execution log

2026-12-21 — Planned from gallery feedback. The animation is an idea
for review. No implementation started.
