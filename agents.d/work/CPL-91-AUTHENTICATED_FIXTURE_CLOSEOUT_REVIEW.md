# CPL-91 — Review authenticated fixture ownership and route readiness

**Work card protocol: 3**

## Goal and constraints

Apply the [closeout review](../context/WORK_CHECKLIST.md#closeout-review) to
[CPL-86 — Reuse authenticated fixture ownership](../work_completed/CPL-86-AUTHENTICATED_FIXTURE_REUSE.md).
Produce a worked example on this card that explains how a capture owns its
fixture through cleanup and how a route reports that its action is usable.
Keep CPL-86 as the snapshot of its original delivery. Fix concrete findings
within its existing contracts and give distinct outcomes their own follow-up.

## Feature Flow

- **Browser capture → Browser test support → SDK.** An authenticated
  overview or participation capture supplies a party template and a callback
  that seeds and captures the fixture. `withDisposableParty` assigns a unique
  ID, saves the party through the SDK, passes the owned party to the callback,
  and deletes that ID when the callback exits. Review the later sandbox smoke
  caller as evidence of reuse and date its introduction separately from CPL-86.
- **Client route → Client logging → Local export.** The party list and
  current pairs routes call `RouteLifecycle.ready()` when their actions are
  usable. Lifecycle records carry the status and usability through browser
  logging to local export. Trace the distinct outcomes for missing data,
  failure, and cancellation where the callers or tests exercise them.

## Acceptance Evidence

- The component map uses the two CPL-86 delivery commits to identify what
  was introduced, changed in place, or reused. It links current callers and
  owners and shows which component controls the party ID, cleanup, and the
  point at which the route action becomes usable.
- The test walkthrough starts with the archived overview and participation
  capture evidence, then follows the fixture handoff inward. Link exact
  scenarios and explain what their assertions establish about overlapping
  runs, preservation of an existing party, and cleanup after failure or
  cancellation. In the route branch, distinguish what the log-history test
  proves about exported records from evidence that callers signal readiness
  at the right time.
- The review records consequential gaps and their disposition. Assess
  whether existing assertions cover save and delete failures, including
  what the caller sees when the capture and cleanup both fail. Use the
  normal slice and validation procedure for warranted fixes and refresh the
  example against the resulting code.

## Plan

1. Trace the delivered diff and current callers. Draft the component map in
   the order above and include a compact diagram of the fixture lifecycle.
2. Read the outermost available evidence and the named test assertions.
   Draft the walkthrough in the same order as the map. Review production
   ownership and reachability separately from test clarity and assertion
   strength, using the [applicable guidance](../context/WORK_CHECKLIST.md#design-and-skill-reviews).
3. Resolve in-scope findings, record any distinct follow-up, and archive
   this card with the final example.

## Execution Log

- Selected CPL-86 because overlapping captures make fixture ownership
  observable and the route branch illustrates the difference between a
  record-format assertion and verification of when a caller emits it.
