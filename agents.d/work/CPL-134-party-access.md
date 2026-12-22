# CPL-134 — Animate Current Pairs widget access failures

**Work card protocol: 4**

## Time

**Initial estimate (2026-12-21, low confidence):** 4 hours.

**Started:** 2026-12-21 at 17:54 EST (local clock).

Assumes existing route results and loading artwork suffice. Allow for
browser checks and design review. The main uncertainty is whether the
client can safely distinguish denial from other failures.

**Revised remaining-work estimate (2026-12-21; low confidence): 1 day.**

Reuse the existing choreography. Allow for packaging, browser checks and
review in the small panel. The main uncertainty is how to share the dancers
and gate the standalone widget without pulling in the application shell.

## Goal and constraints

**Start here.** A viewer looking at the Current Pairs widget in the
[team board](../../deploy/dashboard/board.yaml) should see the failure
dance when its request fails. The live 1.1.1083 panel currently shows
only “Pairs unavailable”. The regular Coupling page received the dance
by mistake. Remove its special failure animation while keeping the useful
recovery text and navigation. Preserve ordinary loading elsewhere.

[RoB’s clarification](../direction-log.md#2026-12-21--widget-recovery-dance)
supersedes the earlier scope and promotion below. Keep visual evidence
local. [CPL-131](CPL-131-current-pairs-widget.md) owns responsive player
cards and backgrounds. [CPL-135](CPL-135-team-board-current-pairs.md)
owns production pins, credentials and hosted verification.

## Feature flow

1. Dashboard opens the approved publisher page. Its [renderer](../../client/src/jsMain/javascript/current-pairs.mjs)
   requests the selected party. With no bearer the proxy rejects the read.
   Missing page approval prevents the widget from loading at all and is
   outside this animation.
2. On failure clear old names and portraits immediately. Keep “Pairs
   unavailable” visible while the cards finish three turns, collide and
   land. Autumn stays upright and Rob tips over and twitches occasionally.
   Support pause, resume and reduced motion. Keep the message neutral.
   Omit personal navigation in the widget.
3. Preserve automatic retry, expiry and cleanup. A repeated failure should
   not restart the dance on every poll. A good read replaces it immediately
   with groups or “No current pairs”, even mid-turn.
4. On the regular signed-in page a failed read should show “We couldn’t
   open this party” and the keyboard-accessible “My parties” link without
   the failure dance. Preserve successful reads and unrelated routes.

## Acceptance evidence

- Reproduce the original scenario in the **packaged widget inside Dashboard’s
  5×2 Current Pairs panel**. Use a local board with the grant and no bearer.
  Record the panel in context at 2115×1440 and a 375 px mobile width.
  Show loading, the collision, landing, ongoing motion and successful retry.
  A standalone mock or full-page capture cannot establish widget behavior.
- Extend the [built widget tests](../../client/widget/current-pairs.test.mjs)
  so a denied read showing only text fails the enabled scenario. Exercise
  denied and failed reads after success, an empty party and cleanup. Check
  motion, clipping, keyboard pause and reduced motion in a real browser.
- Separately verify the regular page retains recovery without the dance.
  Label each capture by surface and flag state.

## Plan

1. Capture both baselines. Trace the widget entry and the existing
   [dance](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/pairassignments/PartyAccess.kt).
   Check how the standalone build can honor `ENABLE_PRERELEASE_FEATURES`.
   Coordinate shared renderer, CSS and fixture edits with CPL-131.
2. Implement the correction behind the flag. Off preserves today’s shipped
   behavior on both surfaces. On shows the widget dance and plain regular
   page recovery. Reuse existing assets and motion support where practical.
3. Show RoB the actual embedded result and the separate regular-page change
   before promotion. After approval verify both flag states and hand the
   published version to CPL-135 for board adoption.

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

2026-12-21 — Reopened scope after RoB saw static text on the deployed
widget. The previous review exercised only the full page. The [scope
error](../failure-log.md#2026-12-21--missed-the-current-pairs-widget-dance)
left the original gallery scenario untested. Neither correction has shipped.

## Visual evidence

These earlier captures cover the regular page only.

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

### 2026-12-21 — Embedded prerelease review

The packaged widget reads `ENABLE_PRERELEASE_FEATURES` at build time.
Changing the HTML after packaging would invalidate the grant. The regular
page uses the runtime client flag. Both reuse the [dance](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/pairassignments/AccessDance.kt).
Keeping it separate from the loader and page avoids importing the router
and flip toolkit into the standalone widget. The original preview embedded portraits. See the correction below.

Open `build/CPL-134/index.html` for the private local review. The Dashboard trial
served packaged bytes on intercepted publisher URLs with a local viewer
issuer and the team board’s 5×2 panel. An explicit anonymous grant allowed
the page to load and local Coupling returned 401. A named credential with
no configured bearer can block page approval before the renderer runs.
Unrelated sources were offline.

- `widget-before-{2115,375}-failed.png` shows the original text.
  `widget-on-2115.mp4` and `widget-on-375.mp4` show the enabled panel
  at 2115×1440 and 375×812. The recordings pad the width by one pixel.
  Both portraits loaded and content fit the 845×112 and 335×128 frames.
  Enter paused and Space resumed. Reduced motion left no active animation.
  A visibility refresh used a simulated empty success through the Dashboard
  proxy. The initial failure used the real local endpoint.
- Signed-in Chromium captures `regular-before-375.png` and
  `regular-off-375.png` show the original recovery with the flag off.
  Compare `regular-before-1100.png` and `regular-on-1100.png` with the
  flag on. Both viewports were 760 px high. Tab and Enter reached My parties.

Awaiting RoB’s visual review before promotion. Keep production pins and
hosted verification with CPL-135.

### 2026-12-21 — Review follow-up

[RoB’s feedback](../direction-log.md#2026-12-21--dashboard-controls-and-shared-portraits)
led to using Coupling’s ordinary PNG imports and shared asset root.
The recordings above predate this delivery change. Dashboard’s pause
state stays inside its React tree. Its publisher page receives the resource
and request replies. [Dashboard #125](https://github.com/robertfmurdock/ze-great-dashboard/issues/125)
tracks initial and live pause state. Use the board control when available
and retain local pause on hosts without that support.
