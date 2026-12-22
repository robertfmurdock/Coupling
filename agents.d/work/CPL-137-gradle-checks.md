# CPL-137 — Show Coupling Gradle work on the team board

**Work card protocol: 4**

## Time

**Initial estimate (2026-12-22):** 1 hour.

Started around 08:38 EST on December 22 from the local clock, including discovery.
Assumes the released plugin and existing tools panel pattern fit. Allow for
Gradle validation. Live GitHub access is the main uncertainty.

## Feature Flow

Maintainers following master see the Build job and test totals today.
Have the existing check and release invocation publish one Gradle check
on the push SHA. Show its progress in the Coupling panel alongside test
results. Keep local and PR builds silent and preserve release decisions.

## Plan

1. Commit this start record.
2. Wire the root plugin, build step and board together. Verify check creation
   and completion against a local receiver, token scope, panel selection and
   retained test results. Live observation requires a later authorized push.

## Execution Log

Opened on master. The ze-great-tools panel already consumes this check format.
