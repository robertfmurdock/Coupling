# CPL-136 — Schedule only the next FrameRunner update

**Work card protocol: 4**

## Time

**Started** 2026-12-21 at 19:16 EST (local clock).

**Initial estimate (2026-12-21, low confidence):** 4 hours.

Assumes a controlled clock can exercise scheduling in the existing
component suite. The main uncertainty is how late callbacks affect
closely spaced frames in the demo and pair spins.

**First close** around 19:30 EST on 2026-12-21 on local master (session
clock and Git history). About 14 minutes elapsed and 9–11 minutes focused,
excluding unattended builds. The existing React effect handled cancellation
and the component suite supported a controlled clock, resolving the main
uncertainties much sooner than estimated.

**Reopened** 2026-12-21 at 19:40 EST (local clock).

**Revised remaining-work estimate (2026-12-21): 1 hour.** Use the existing
controlled clock to exercise overdue frames. Allow for browser verification.

**Final close** around 19:53 EST on 2026-12-21 on local master (session
clock and Git history). About 37 minutes elapsed in total, including
10 minutes between close and reopening. Roughly 13–17 minutes focused
across both slices, excluding build waits and a six-minute gap before
the reopening commit whose cause is unclear. The existing clock and
Chrome probe covered the new cases with little setup.

## Goal and constraints

Keep Coupling’s animations on time without scheduling work that outlives
the page. Preserve the choreography, speed settings and final controls
with either prerelease flag value. Leave the pausable CSS dance from
[CPL-134](../work/CPL-134-party-access.md) alone. No current FrameRunner caller
needs a pause or resume API.

## Feature flow

1. [LoadingPage](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/demo/LoadingPage.kt)
   now produces its repeating steps lazily. It and the unchanged
   [DemoPage](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/demo/DemoPage.kt)
   pass offsets at normal speed. Direct previews still bypass playback.
2. [PairAssignmentsAnimator](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/pairassignments/spin/PairAssignmentsAnimator.kt)
   supplies the party speed and renders the actions at End or immediately
   when animations are disabled.
3. [FrameRunner](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/FrameRunner.kt)
   takes the first value for initial render. Its mount effect walks the
   remaining iterator one frame ahead. Each wait uses the offset divided
   by speed, rounded to milliseconds, and elapsed monotonic time.
   When a callback runs late, the runner reads ahead to the frame due
   now, skipping obsolete renders and keeping the next future frame.
   On-time ties still render in sequence order.
   React cleanup cancels the wait and clears the timeout. Exhaustion leaves
   the last value in state.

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

## Outcome

Both flag states use the same timing. A loader-sized run fell from 1,401
pending timers at mount to one. After a stall, the next callback can
reach the final controls without another timeout for each missed frame.
Catch-up still generates the intervening states. Browser scheduling and
the cost of generating a large spin can still affect when users see it.

## Execution log

2026-12-21 — Planned during the CPL-134 animation reuse review. The
callback count follows from source inspection. Runtime cost has not
been measured. Implementation has not started.

2026-12-21 — Earlier tests covered the pictures and controls but missed
timer ownership. A controlled clock reproduced eager scheduling in the
mounted runner. Removed the timeout transformation helpers and made
loader generation lazy after tracing the eager fold upstream.

2026-12-21 — Reopened after RoB raised the risk of delayed frames
extending playback. A separate timer for each overdue step can build
a backlog even though future deadlines are absolute.

2026-12-21 — Reproduced the backlog with one callback arriving after
several deadlines. Replaced per-step waits for obsolete frames with one
scan using elapsed time, as agreed with RoB.

## Closeout review

[FrameRunnerTest](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/FrameRunnerTest.kt)
checks first paint and reads, replaces the runner after one step and
advances past the next deadline. The speed test delivers the 50 ms callback
at 80 ms, checks the next deadline at 150 ms and observes both tied frames
and the final DOM. TestMints review added a nonzero clock origin and DOM
checks. The design and Modern Web Guidance reviews kept one cancellable
wait and left reduced motion and CSS choreography with their existing owners.

A temporary Chrome probe mounted LoadingPage and observed one timer, then
zero after cleanup. It drove the demo sequence through the runner to its
last CurrentPairs value, checked the frame-zero preview and reached the
spin action. [DemoInteractionTest](../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/DemoInteractionTest.kt)
checks final return-link focus separately.
[ReducedMotionTest](../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/ReducedMotionTest.kt)
covers bypassing and interrupting spins. No real-time pacing measurement.

The second TestMints review distinguished lateness within a single
step from missing several. At 350 ms the mounted runner shows only
the initial and 300 ms frames, reads through 400 ms and schedules that
deadline. At double speed one callback at 160 ms shows the 150 ms final
frame and leaves no timer. The first implementation showed frame 1 in
both cases. A follow-up Chrome probe delivered one callback after a
simulated three-minute stall for each of the demo sequence and spin,
reaching the final demo state and the spin action. The whole-change
review kept catch-up in FrameRunner and found no caller changes needed.

## Retro

The clearest improvement was tracing the loader back through its fold.
Limiting timers alone would still have built every frame on first use.
I would keep the small clock test at the component boundary. It makes a
late callback reproducible without waiting for a long animation or
depending on browser load.

The original late-callback test let the runner recover before its next
deadline. That proved the deadline calculation but missed the backlog.
Firing exactly one callback past several deadlines exposed the difference.
