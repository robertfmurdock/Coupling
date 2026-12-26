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

**Closed** around 23:18 EST on 2026-12-21 on local master. About
5 hours 25 minutes elapsed from the recorded start, including a gap of
roughly 3 hours 50 minutes between the first promotion and reopening.
Session activity and Git history suggest roughly 1–1½ hours focused,
excluding waits. The estimate is uncertain across sessions. Reusing the
CPL-131 browser fixture and loading artwork shortened the second pass.

## Outcome

RoB approved promotion on 2026-12-21. With either value of
`ENABLE_PRERELEASE_FEATURES`, a failed Current Pairs read clears the
widget’s saved names and portraits and shows “Pairs unavailable” with
the dance. The signed-in page offers “My parties” without the dance.
Neither surface infers why a party is unavailable.

The release change is on local master. Boards already pinned to 1.1.1083
keep the old widget until [CPL-135](CPL-135-team-board-current-pairs.md)
adopts a published version and verifies it live.
[CPL-131](CPL-131-current-pairs-widget.md) owns player sizing and
backgrounds. The widget keeps a pause button until
[Dashboard #125](https://github.com/robertfmurdock/ze-great-dashboard/issues/125)
provides the board’s pause state.

## Feature flow and closeout review

1. The [packager](../../client/widget/package.mjs) sets Coupling’s shared
   asset root before loading the [publisher page](../../client/widget/page.mjs).
   The page uses the assigned resource in requests over the Dashboard port.
   [Package tests](../../client/widget/package.test.mjs) verify the content
   policy, script hashes, manifest and grant. A failed page approval prevents
   the widget from running at all.
2. The [renderer](../../client/src/jsMain/javascript/current-pairs.mjs)
   keeps its refresh and expiry timers. A failed or expired read now calls
   [pairsUnavailable](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/CurrentPairsWidget.kt)
   with the normal portrait URLs. [AccessDance](https://github.com/robertfmurdock/Coupling/blob/c2133d0f6dbeaa28560a0e6aa117973b9a56d5ec/client/src/jsMain/kotlin/com/zegreatrob/coupling/client/pairassignments/AccessDance.kt)
   reuses the loader’s two players and PlayerCard. After three turns the
   [widget stylesheet](../../client/src/jsMain/javascript/current-pairs.css)
   animates the collision, landing and twitch. Reduced motion shows the
   landing immediately.
3. The [built page test](../../client/widget/current-pairs.test.mjs)
   receives a good reading followed by a failed port reply and requires
   dancers. This catches the original text-only failure that page-only
   review missed. Denial, partial response and transport scenarios check
   that stale names disappear, repeated failures preserve the same dancer
   and an empty success replaces it. Other cases cover expiry, portrait
   removal and cleanup while paused.
4. The signed-in [Current Pairs route](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/pairassignments/CurrentPairsPage.kt)
   gives [CouplingQuery](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/routing/CouplingDataLoadWrapper.kt)
   a missing-party check and [plain recovery](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/pairassignments/PartyAccess.kt).
   [CurrentPairsAccessTest](../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/CurrentPairsAccessTest.kt)
   checks the link target for a null party and verifies that a rejected
   query ends loading without exposing transport details. Both exclude dancers.

The whole-card design, Gradle and TestMints reviews removed the preview
packaging input, duplicate scenarios, custom loading override and page-only
dance wiring. Modern Web Guidance informed the motion review. The real
frame is the evidence for clipping, pause and reduced motion. Captures
remain local at RoB’s request.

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
page uses the runtime client flag. Both reuse the [dance](https://github.com/robertfmurdock/Coupling/blob/c2133d0f6dbeaa28560a0e6aa117973b9a56d5ec/client/src/jsMain/kotlin/com/zegreatrob/coupling/client/pairassignments/AccessDance.kt).
Keeping it separate from the loader and page avoids importing the router
and flip toolkit into the standalone widget. The original preview
embedded portraits. See the correction below.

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

### 2026-12-21 — Review follow-up

[RoB’s feedback](../direction-log.md#2026-12-21--dashboard-controls-and-shared-portraits)
led to using Coupling’s ordinary PNG imports and shared asset root.
The recordings above predate this delivery change. Dashboard’s pause
state stays inside its React tree. Its publisher page receives the resource
and request replies. [Dashboard #125](https://github.com/robertfmurdock/ze-great-dashboard/issues/125)
tracks initial and live pause state. Use the board control when available
and retain local pause on hosts without that support.

### 2026-12-21 — Release evidence

RoB approved the corrected widget and page. The package produced identical
files with the flag off and on. The local gallery now uses the promoted
build. In `build/CPL-134/`, `widget-release-2115.mp4` and
`widget-release-375.mp4` repeat the embedded trial at the same viewports.
Both shared PNGs loaded. The frames fit the cards and controls during turns
and after landing. The local anonymous request returned 401 and the
visibility refresh used a simulated empty response. Keyboard pause and
resume worked and reduced motion stopped all widget animations.

`regular-release-off-375.png` and `regular-release-on-1100.png` show plain
signed-in recovery at 375×760 and 1100×760. Tab and Enter reached the party
list in each case. No hosted verification or publishing was performed.

## Retro

I first verified the wrong surface and later embedded the portraits before
trying Coupling’s normal asset path. Both choices hid the actual constraints
from review. The packaged panel made the duplicate pause controls obvious
and the shared PNGs worked once the page supplied the normal asset root.
For the next widget change, start by showing the ordinary implementation
in the real board slot.
