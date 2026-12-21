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

1. Review the local study with RoB. Decide scope, wording, movement
   and destination before implementation. Proposal below.
2. Capture the signed-in baseline at 375 px and desktop width. Test the
   selected transitions at the page boundary, implement behind the flag
   and capture both flag states. Check native keyboard navigation and
   reduced motion. Seek owner approval before promotion.

## Execution log

2026-12-21 — A bare party link redirects to Current Pairs. The GraphQL
`party` resolver returns null when authorization fails without confirming
existence. The SDK rejects GraphQL errors. On an otherwise successful
response with a null party, `CurrentPairsForParty` records the failure
and renders no child. The provider still exists, so the shared loader
does not reach `notFoundContent`. A thrown query error instead resolves
through the loader's null error result and shows the generic home link.

**Proposal for review.** Start with the signed-in Current Pairs page.
Use “We couldn’t open this party” and “My parties” linking to `/parties/`
for an unavailable party. Keep transport copy neutral. Never infer denial
from null. A denial-specific message would need an explicit contract.
Keep the normal board for a present party without a rotation. Leave other
routes and the shared default alone.

The local study at `build/CPL-134/index.html` pairs CPL-131 captures with
a mock page. The first version had a single turn and a short stumble. Show the message and link immediately.
Skip movement when disabled. The mock destination and simulated DOM checks
do not establish application navigation or browser rendering. Build cleanup
can remove the study.

The widget uses the board credential. A personal party list cannot repair
that grant. Keep “Pairs unavailable” and automatic refresh. The built
widget tests demonstrate clearing on null, partial errors and transport
failure, then recovery to “No current pairs”. CPL-131 also captured a
wrong-party response, revocation and restoration. No product edits yet.

2026-12-21 — Following [RoB’s feedback](../direction-log.md#2026-12-21--party-access-motion-study),
the revised study shows three turns, a collision and a staggered landing.
Autumn stays upright. Rob tips over and twitches occasionally. The study
offers pause and a static reduced-motion view. The longer loading time
is for review only. Never delay recovery to complete a spin.
Local `build/CPL-134/motion.mp4` illustrates the same choreography with
a separate rendering. Native browser review remains open.
