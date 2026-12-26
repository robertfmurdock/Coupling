# CPL-138 — Use the loading dance when Current Pairs is unavailable

**Work card protocol: 4**

## Time

**Initial estimate (2026-12-26):** 2 hours.

Started 2026-12-26 around 10:40 EST from session activity. Includes browser review
and Gradle waits. Pause and resume are the main uncertainty after CPL-134.

## Feature Flow

Dashboard viewers see LoadingScreen while Current Pairs reads. A failed or
expired reading switches to AccessDance. Today its PlayerCards move through
independent CSS keyframes. In prerelease, reuse the loader's opening frames
and animation system before the collision, landing and twitch. Retain status,
pause, resume, reduced motion and recovery. Preserve the released path with
the flag off. Continue across the read only if simple.

## Plan

1. Record the start and scope. The expired AWS login delayed this commit.
2. Exercise the built widget and compare the opening to the loader. Review
   the transition, landing and controls at compact and wide dashboard sizes.
   Keep the shared sequence in prerelease for owner review.

## Execution Log

CPL-134 checked the dance outcome but did not require the loader's frames.
RoB requested “ideally even use a bunch of the same initial frames we use for the loading.”
