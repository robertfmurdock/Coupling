# CPL-138 — Use the loading dance when Current Pairs is unavailable

**Work card protocol: 4**

## Time

**Initial estimate (2026-12-26):** 2 hours.

Started 2026-12-26 around 10:40 EST from session activity. Includes browser review
and Gradle waits. Pause and resume are the main uncertainty after CPL-134.

## Feature Flow

CurrentPairsReading shows the saved groups while a reading is valid.
With `ENABLE_PRERELEASE_FEATURES` off at packaging time, LoadingScreen
and AccessDance continue to handle pending and unavailable readings.
With it on, WidgetDance uses the same cards and runner across those
states. A fresh reading replaces the dance. Query and expiry rules stay
the same.

## Plan

Review the prerelease recording with RoB before promotion. No deployment
or change to the team board pin is included.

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
selects [WidgetDance](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/demo/WidgetDance.kt)
only for the prerelease package. One FrameRunner and a stable pair let the
in-progress turn finish before two further loader turns and the ending.
A refresh failure after a successful reading starts from the first frame.
The [runner test](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/FrameRunnerTest.kt)
checks that pausing with 60 ms left preserves that interval. Existing loading,
demo and spin callers omit the optional pause input.

## Visual evidence

Local Chromium team board fixture with synthetic responses, 2115 × 1440
and 390 × 844 viewports. The wide panel capture is 857 × 126 and the compact
one is 356 × 129. Inspection caught an overlap with the status and a missing
flash. Positioning the dance within its grid cell and putting the impact
marker on the frame wrapper fixed both. The cards shift left to make room
for the status while their turn continues. Local captures in
`client/build/reports/current-pairs/` include paused, landing, landed and
landed-compact PNGs and a 360 × 126 crop in `CPL-138.mp4`. No external upload.
