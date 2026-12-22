# CPL-136 — Schedule only the next FrameRunner update

**Work card protocol: 4**

## Time

**Started** 2026-12-21 at 19:16 EST (local clock).

**Initial estimate (2026-12-21, low confidence):** 4 hours.

Assumes a controlled clock can exercise scheduling in the existing
component suite. The main uncertainty is how late callbacks affect
closely spaced frames in the demo and pair spins.

## Goal and constraints

Keep Coupling’s animations on time without scheduling work that outlives
the page. Preserve the choreography, speed settings and final controls
with either prerelease flag value. Leave the pausable CSS dance from
[CPL-134](CPL-134-party-access.md) alone. No current FrameRunner caller
needs a pause or resume API.

## Feature flow

1. LoadingPage, DemoPage and PairAssignmentsAnimator supply a sequence
   of frames. Each delay is an offset from the start. Pair spins also
   supply the party’s animation speed.
2. [FrameRunner](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/FrameRunner.kt)
   renders the first frame immediately, then walks the whole sequence
   and schedules a timeout for every frame. The standard loading sequence
   has an initial frame and 100 repetitions of 14 steps, so even a brief
   load schedules 1,401 callbacks. The runner keeps no handles to cancel.
3. Advance through the sequence on demand. Keep at most one pending
   callback per runner, calculate deadlines from the original start and
   cancel pending work on unmount. Leave the final frame visible.

## Acceptance evidence

- Use a controlled clock and a long sequence to show bounded scheduling
  and consumption. Unmount before the next deadline, advance past it and
  verify no pending callback, further frame reads or updates remain.
- Check immediate first paint, ordering, equal deadlines and completion.
  At double speed, frames at 100 and 300 ms are due at 50 and 150 ms.
  If the first callback runs at 80 ms, the second is still due at 150 ms.
- Check that navigation during loading stops the old runner, the demo
  reaches its last frame, and a completed spin exposes its actions.
  Preserve existing reduced-motion behavior and direct frame previews.
  Compare pending timer counts with the current loader. Avoid real-time
  waits for the full sequence.

## Plan

1. Record and commit the start time. Trace the three callers and check
   existing timing and final-state coverage.
2. Reproduce eager scheduling and missing cleanup in client/components.
   Implement bounded scheduling, simplify the timeout helpers and verify
   the callers. Review any visible timing differences before shipping.

## Execution log

2026-12-21 — Planned during the CPL-134 animation reuse review. The
callback count follows from source inspection. Runtime cost has not
been measured. Implementation has not started.
