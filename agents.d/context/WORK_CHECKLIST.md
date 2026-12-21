# Work Cards and Safe Slices

Use a card for multi-commit work or handoffs; declare a single-slice design in the
conversation. Follow [AGENTS.md](../../AGENTS.md) for delivery and validation.

## Open a Card

Create `agents.d/work/CPL-N-<description>.md` with title
`# CPL-N — Specific outcome`. New or substantively revised cards put
`**Work card protocol: 4**` below the title. Protocol 4 adds a
[retro](WORK_CLOSEOUT.md#retro) after the closeout review. Apply current
closeout guidance to active and reopened cards. Preserve the recorded
protocol version on closed snapshots.

Run `./gradlew -q nextWorkCardId --prefix=CPL` for the next number across
`work/` and `work_completed/`. The suggestion does not reserve the ID.
Coordinate with other contributors. Keep the ID and filename when moving the card.

## Read a Card

Run the Work Cards Gradle tasks from the repository root. They leave the
Markdown files unchanged. Substitute the card ID and heading as needed.

- `./gradlew -q listWorkCards --card-status=archived` lists completed work.
  Use `--card-status=all` to include active work too.
- `./gradlew -q explainWorkCard --card=CPL-82 --section="Execution Log"`
  reads one section with line numbers. Omit `--section` for the whole card.
- `./gradlew -q findWorkCardReferences --card=CPL-82` finds incoming inline
  Markdown links. Before moving a card, also search for other link formats.
- `./gradlew -q showWorkCardExample` prints a completed protocol 3 card
  that predates the retro.

## Estimate and Record Time

**Estimate before starting.** Share one estimate with the owner when deciding
whether to start. Brief discovery is fine and counts toward actuals. In
**Time**, put each estimate on its own line so `./gradlew -q listWorkCards`
reports the latest alongside the card path.

- `**Initial estimate (2026-12-09):** 2 hours.`
- `**Revised remaining-work estimate (2026-12-10; low confidence): 1 day.**`

Choose **1 hour, 2 hours, 4 hours, 1 day, 3 days, 5 days, 2 weeks or 4 weeks**
of remaining effort. Allow eight focused hours per day and five days per week.
Calendar time includes waits. State scope, assumptions, likely waits, biggest
uncertainty and comparable cards if available. Flag weak evidence. If the
work exceeds four weeks or resists estimation, explain and size the next slice.

Keep the original estimate. Append dated revisions and reasons when scope or
evidence changes materially. For work already underway, estimate only the
remaining scope and label when you did so.

**Start.** Make recording and committing the start timestamp the first plan
step before substantial investigation or implementation. A new card can
include it alongside the estimate. Use the recorded start even if the commit
lands later.

**Close.** Record approximate dates, times, zone and sources. Completion is
the later of acceptance and integration on `master`. Record a relevant push
separately and count it toward completion only if acceptance requires it.
A commit timestamp alone cannot prove when `master` moved.

- **Elapsed** covers start to completion. Include substantial gaps and note
  their approximate duration and cause when known.
- **Focused** sums contributors' active effort, including concurrent work,
  discovery, review and validation. Exclude time away and unattended waits.

Use activity records and history for rounded actuals, including durations
under an hour. Use a range if useful. Flag material uncertainty and mark
missing evidence unknown, never zero. Explain major deviations. Update totals
on reopening and leave closed snapshots intact.

Use [contribution data](ARCHITECTURE_CANONICAL.md#commit-subjects-and-contribution-data)
only for comparison. First-commit cycle time spans first commit to release
tag or untagged save. It omits earlier work and can span multiple cards, so it
cannot establish elapsed or focused time.

## Define Done and Plan the Slices

State the audience, outcome, scope and compatibility constraints. For
[investigations](#investigations), name the decision at stake. Define
[acceptance evidence](#prefer-existing-delivery-evidence) and its limits.
For a defect, explain how it escaped and identify one automated check that
catches recurrence at the owning boundary. Reuse normal delivery or extend
an existing check before adding one.

Keep these sections in order. Update only what changed.

1. **Feature Flow** traces caller intent through the command or query to
   the observable result. Show what crosses each boundary, what works today
   and where the card stops. Mark any future wiring.
2. **Plan** lists remaining independently releasable slices and decisions.
   Put the next action and blockers first. Describe each outcome using the
   flow's names for operations and owners.
3. **Execution Log** records landed slices, consequential evidence, gaps and
   decisions in order. For a change of direction explain why, what changes
   next and which earlier decision it supersedes.

Use the relevant flow in the [pre-test discussion](../../AGENTS.md#test-implement-and-review).
Explain the slice's independent value. Prefer an existing operation. For a
new API, name the caller and required [contract](ARCHITECTURE_CANONICAL.md#commands-and-automatic-work).
Describe incubation by [flag state](ARCHITECTURE_CANONICAL.md#build-and-deployment)
and eventual unconditional behavior. Avoid environment-specific rollout
plans or configuration.

## Design and Skill Reviews

- For visible UI changes, include a design review in the slice plan. Name the
  states and viewport sizes that matter and capture the affected baseline before
  editing. Before handoff, inspect the rendered result in its page context for
  hierarchy, readability, spacing, interaction, and Coupling's
  [visual character](PLAYBOOK_CODE_STYLE.md#visual-character). Include
  representative long content or empty states where they affect the design.
  Frame evidence around the behavior being reviewed, including content below
  the fold when relevant. Address in-scope findings before requesting feedback.
  Record before and after captures as
  [visual evidence](TESTING_BROWSER.md#record-visual-evidence).
- Review tests separately using [Testing](TESTING.md) and `$testmints` when
  installed. Check that consequential assertions detect plausible regressions
  at the boundary that owns the behavior.
- For Gradle build logic, review the affected setup with
  `$gradle-best-practices`. For web UI, consult Modern Web Guidance before
  editing and check the rendered result against the applicable guidance.
  Use the corresponding repository playbooks and record decisions, accepted
  tradeoffs, or remaining gaps that affect delivery.
- These reviews run again on the whole change at closeout; see the
  [whole-change refactor pass](WORK_CLOSEOUT.md#whole-change-refactor-pass).

## Investigations

**Frame the question.** Explain why it matters, who owns the decision and
which behavior must hold. Distinguish those requirements from exploratory
cases. Choose a result the audience can use directly, such as a design note,
a reproducible example or an actionable follow-up card.

**Weigh the evidence.** Revisit the original constraints. Separate observations
from inferences and name the limits. If an assumed cost competes with a
demonstrated failure, label the assumption and explain which priority drives
the answer. Show how another plausible priority changes the answer or resolve
the ambiguity with the owner.

**Report the result.** Keep findings and requested advice distinct in both
the card and handoff. Tie recommendations to the agreed criteria. Record
adoption only when the decision owner authorizes it.

## Keep the Writing Focused

Write for the next contributor deciding what to do and why. State each
contract and evidence requirement once. Record decisions, reasons, outcomes,
blockers and next actions. Omit editing history, routine activity, pass
counts and details already available in linked evidence.

Link shared procedures and describe only task-specific constraints or
exceptions. Put lasting rules in their [owning guides](README.md#maintaining-guidance)
and link them from the card.

Include a revision only when it helps reproduce evidence or explains a
decision. Link the issue or run if it already identifies the revision. Skip
commits that only add the SHA of work already recorded.

Card-only commits follow the usual [push authorization](../../AGENTS.md#contribution-protocol).
Once authorized, don't batch them solely to avoid triggering a release.

## Keep Cards Independently Deliverable

Give each card one independently useful outcome and each slice one owner
across layers. Link related cards. An umbrella needs its own integration or
acceptance outcome.

Coordinate overlapping edits. Either contributor can deliver a shared change
first. The other reuses it and records the evidence. Avoid reciprocal handoffs,
speculative abstractions and duplicate implementations.

Before ordering cards, try a smaller outcome, an existing contract or keeping
dependent work together. For an unavoidable prerequisite, name the missing
capability, why shipping depends on it and what will unblock the card. Remove
satisfied prerequisites on resume.

## Prefer Existing Delivery Evidence

Use the signals that would catch a failure. Tests, configuration, provider
guarantees and observed delivery results may suffice. Link relevant CI,
deployment and health evidence. Never infer success from elapsed time or
require deployment for a build-only refactor.

Add a check only for a concrete gap. A live site alone cannot prove correct
permissions, data, accessibility, appearance or performance. Specify a pass
condition. Label inferences and separate optional probes from acceptance.
Difficulty obtaining stronger proof alone needn't delay closure.

When claiming local release evidence, use CI inputs such as `-Pversion`,
resolve the same task graph and exercise the artifact as a consumer would.
Keep any required post-release observation.

Flag special access, owner action, provider help, instrumentation,
infrastructure or observation time during planning or as soon as discovered.
Explain the decision, evidence gap and who can resolve it. Settle material
uncertainty before relying on the check.

Reuse existing capabilities and follow [tooling guidance](TOOLING_LIFETIME.md).
Infrastructure needs a concrete requirement and explicit authorization.
The [read-only cloud rule](../../AGENTS.md#commands-and-constraints) still applies.
Before adding production logs and waiting for traffic, exhaust existing
evidence, targeted checks and owner clarification. Agree on the decision,
observation window and whether expected traffic can answer the question.

## Resume, Deliver, and Close

- On resume, inspect Git state, commits, tests and [prior evidence](TESTING.md#resuming-an-inherited-implementation).
  Check the [start record](#estimate-and-record-time) before beginning work.
- Follow the [contribution protocol](../../AGENTS.md#contribution-protocol).
  Update the flow, plan and log as slices land or direction changes. If paused
  or blocked, leave it active with the next action and enough detail to resume edits.
- Once acceptance evidence is complete, [close the card](WORK_CLOSEOUT.md).
