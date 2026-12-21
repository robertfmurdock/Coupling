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

1. A signed-in party link opens Current Pairs. Show the two cards
   and progress while the query runs.
2. For a null party or a failed read, immediately show “We couldn’t open
   this party” and “My parties” linking to `/parties/`. No denial-specific
   signal exists. Keep the text neutral and clear prior party details.
3. Finish three turns, bump, then leave Rob twitching and Autumn upright.
   Offer pause and resume. Skip motion when disabled.
4. A present party uses the normal board even without a rotation. Leave
   the widget and other routes unchanged.

## Acceptance evidence

- Capture loading, denial, recovery and reduced motion in the affected
  surfaces. Verify the message and recovery action with keyboard navigation.
- Compare missing or ambiguous results, transport errors and an authorized
  empty party. Keep ambiguous failures neutral. A null result alone cannot
  establish denial. Check that unrelated missing routes are unchanged.
- After promotion, confirm recovery with `ENABLE_PRERELEASE_FEATURES`
  both off and on.

## Plan

Promotion approved. Visual evidence remains local pending authorization
to publish the captures for closeout.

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
a mock page. The first version had a single turn and a short stumble.
Show the message and link immediately.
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

2026-12-21 — RoB approved implementation of the revised study. Current
Pairs supplies optional feedback to `CouplingQuery` so a nested null and
a failed read both reach the recovery view. A fast result previously cut
the dance short in the first implementation. Now only the dancers wait
for the turns. The local portraits remain distinct with external avatars
disabled. The browser suite loads the production animation rules to
verify pause and reduced motion.

2026-12-21 — [RoB approved promotion](../direction-log.md#2026-12-21--promote-party-access-recovery).
[Current Pairs](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/pairassignments/CurrentPairsPage.kt)
now supplies its feedback unconditionally. The route tests exercise the
missing party and transport failure with the default flag off. Both
previously failed to expose recovery. The existing shell fallback stays
covered separately.

The loading page and recovery dance share `loadingDancers()`, `PlayerCard`
and `useAnimationsDisabled()`. The normal loader retains its frame sequence.
`FrameRunner` schedules the sequence up front with no pause or resume.
CSS animation iterations let the failure dance count turns and pause
even during the recurring twitch without delaying the recovery link.

## Visual evidence

After promotion, Playwright captured `promoted-375.png` with the client
flag overridden off and `promoted-1100.png` with it on. Both runs
observed the turns and twitch, then reached the party list by keyboard.

Earlier local Playwright captures in `build/CPL-134/` at 375×760 and 1100×760
use the width suffix on `before`, `loading`, `impact`, `after`, `reduced`
and `empty` PNGs. The baseline overrides the client flag off. The local
server supplies the enabled configuration. Tab and Enter reached the
party list. Emulated reduced motion produced no running dance.
`current-pairs.mp4` (480×680) shows the application after a simulated
null response on a disposable party. The prior name cleared and the
next real read restored the empty board (`restored.png`). This checks
revisits, not live revocation notifications. No external uploads yet.
