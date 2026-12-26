# CPL-138 — Use the loading dance when Current Pairs is unavailable

**Work card protocol: 4**

## Time

**Initial estimate (2026-12-26):** 2 hours.

Session activity and local master history put the work at roughly 10:40
to 11:03 EST on 2026-12-26. About 23 minutes elapsed and 14–17 minutes
focused, including discovery. The largest gap was about four minutes
waiting for AWS login. Reusing the loader and board fixture made the
handoff and browser review quicker than estimated.

## Feature Flow

[CurrentPairsReading](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/CurrentPairsWidget.kt)
shows valid groups or passes the pending state to
[WidgetDance](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/demo/WidgetDance.kt).
A failed read keeps the dancers mounted as the progress indicator gives
way to the status and pause control. Expiry after a valid rotation starts
a new dance. A fresh reading replaces it. Reduced motion skips to the landing.

## Plan

RoB approved promotion on December 26. The shared dance is the default
with either value of `ENABLE_PRERELEASE_FEATURES`. Publication and adoption
of a new [widget pin and grant](../../client/widget/README.md) are separate.

## Execution Log

The AWS login expired before the start commit. Work continued locally
using the original start time until the configured login was renewed.

CPL-134 checked the dance outcome but did not require the loader's frames.
RoB requested “ideally even use a bunch of the same initial frames we use for the loading.”

The original widget never put Autumn first during a turn. The
[packaged browser scenario](../../client/widget/package.test.mjs) now
holds the reading until the first swap and checks the same card survives
failure and a further swap. It observes the collision flash, sideways
landing and reduced-motion layout. The extra browser case takes about
six seconds locally including the actual dance.

[CurrentPairsReading](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/CurrentPairsWidget.kt)
initially selected [WidgetDance](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/demo/WidgetDance.kt)
only for the prerelease package. One FrameRunner and a stable pair let the
in-progress turn finish before two further loader turns and the ending.
A refresh failure after a successful reading starts from the first frame.
The [runner test](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/FrameRunnerTest.kt)
checks that pausing with 60 ms left preserves that interval. Existing loading,
demo and spin callers omit the optional pause input.

After seeing the preview RoB replied “approved”. Switching the browser
test to the release package first reproduced the missing swap. Removed
AccessDance, its card keyframes, and the preview package task and flag
argument. The release package now exercises the approved path directly.

## Visual evidence

Local Chromium team board fixture with synthetic responses, 2115 × 1440
and 390 × 844 viewports. The wide panel capture is 857 × 126 and the compact
one is 356 × 129. Inspection caught an overlap with the status and a missing
flash. Positioning the dance within its grid cell and putting the impact
marker on the frame wrapper fixed both. The cards shift left to make room
for the status while their turn continues. Local captures in
`client/build/reports/current-pairs/` include paused, landing, landed and
landed-compact PNGs and a 360 × 126 crop in `CPL-138.mp4`. No external upload.

## Closeout review

The production review traced the [loader turn](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/demo/LoadingScreen.kt)
through [FrameRunner](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/FrameRunner.kt)
to [LoadingPageFrame](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/demo/LoadingPageFrame.kt).
The widget supplies a stable pair for the whole sequence. PlayerCard and
the flip renderer are shared. CSS supplies the flash. The build review
found no remaining preview consumers in development, CI or publication.

The test review paired “unavailable pairs finish the loading dance, pause
and land” with the remaining-time test above. The [renderer tests](../../client/widget/current-pairs.test.mjs)
cover denial, retry, recovery, expiry and cleanup through the packaged
entry point. Local browser evidence uses synthetic responses. No live
board was changed.

## Retro

Keeping the cards mounted made the optional handoff small. The frame
recording caught the missing flash even when the landing looked right.
Watching for the flash event avoids trying to sample a brief pose on
a busy test machine.
