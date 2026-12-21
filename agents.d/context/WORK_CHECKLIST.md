# Work Cards and Safe Slices

Use a card for multi-commit work or handoffs; declare a single-slice design in the
conversation. Follow [AGENTS.md](../../AGENTS.md) for delivery and validation.

## Open a Card

Create `agents.d/work/CPL-N-<description>.md` with title
`# CPL-N — Specific outcome`. New or substantively revised cards put
`**Work card protocol: 3**` below the title. Protocol 3 adds the closeout
review and snapshot rules. Apply it when closing an active card, including a
reopened card. Preserve the recorded protocol version on closed snapshots.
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
- `./gradlew -q showWorkCardExample` prints a completed protocol 3 card.

## Estimate and Record Time

Run `./gradlew -q listWorkCards` to list open cards
with their estimates and file paths. In the Time section, put each card-level
estimate on its own line, using a label such as
`**Initial estimate (2026-12-09):** 2 hours.` or
`**Revised remaining-work estimate (2026-12-10; low confidence): 1 day.**`.
Append revisions in order so the report can show the last recorded estimate.

Before substantial investigation or implementation, add a **Time** section to
the card and surface the estimate to the maintainer when deciding whether to
start. A little discovery to understand scope is fine; include it in actuals.
Use one of these estimate sizes: **1 hour, 2 hours, 4 hours,
1 day, 3 days, 5 days, 2 weeks, or 4 weeks**. One hour is the minimum, even
when a task looks quicker. A day represents roughly 8 hours of focused work;
five days is a working week. Focus generally cannot be sustained around the
clock, so 8 focused hours usually imply at least a calendar day and 16 focused
hours about two working days. Calendar time can be longer when work pauses,
needs review or waits for external events.

Choose a single size that represents the expected remaining work, not a
promise or a deadline. State the scope, assumptions, likely waits and largest
uncertainty, and cite comparable completed cards when available. If there is
little evidence, say so rather than presenting the estimate as calibrated. If
the scope may exceed four weeks or cannot be sized meaningfully, say so and size
the next useful slice instead. These sizes apply to estimates; record actual
focused and elapsed time in appropriate coarse units, even if under an hour.

Keep the initial estimate unchanged for comparison. If scope or evidence changes
materially, add a dated revised estimate and why, without replacing the original.
When starting an existing card without an estimate, record one before substantial
remaining work and label its scope and timing; do not invent a retrospective
initial estimate.

When substantial work starts, record the start timestamp in the Time section and
commit that card update before substantial implementation. A newly opened card
can include its estimate and start in that commit; for a previously planned
card, use an update to the existing card. This gives the start record its own
history, including if later work pauses. Follow the normal validation and
authorization rules for commits and pushes. Use the recorded timestamp as the
work boundary: a commit can be delayed or rewritten, and a release may include
only part of a card's work.

Record approximate start and completion times with dates and time zone, using
coarse units suited to the work. Completion is no earlier than the card's
accepted work being integrated onto `master`; work on a branch
or an unintegrated commit is not done. Use the later acceptance or integration
milestone when both are needed. Record a push separately when relevant, and use
it as the endpoint when the card's acceptance requires it. Pushing still needs
authorization. Record the approximate time and its source; if the integration
time is unavailable, label the approximation rather than assuming a commit
timestamp proves when `master` moved. Minute-level precision is not required.

At closeout record:

- **Elapsed:** the calendar duration between starting and completion, including
  pauses, waiting and time away through that completion boundary. Note substantial
  gaps between work sessions or contributions that are unlikely to be active
  work or ordinary short breaks.
  Record their approximate duration and cause when known, such as a pause,
  blocker or time away; label uncertain causes and boundaries rather than
  guessing. Keep these gaps in elapsed time and exclude them from focused time.
- **Focused:** the approximate total active time spent on the card, including
  investigation, implementation, review and validation. Include active work
  by contributors; do not count unattended waits as focused time. Sum concurrent
  contributors' active time as effort, not elapsed time.

Use timestamps, session records and commit history where available. When they
are incomplete, give a best-effort rounded focused-time estimate using the work
and known activity as context. Approximation is expected; mention uncertainty
only when a specific gap materially affects the number. Use a range when it
communicates more than a single number. Use unknown only when
there is too little basis even for a rough estimate, and do not treat it as zero.
Note major reasons actuals differed from the initial estimate, including scope
changes. Do not backfill closed cards with invented measurements. When a card
reopens, update its totals to include the additional work; a rough estimate is
fine when exact times are unavailable.

Use existing contribution data as a comparison when relevant, with its boundaries
identified. Digger groups commits by release, and Coupling's first-commit cycle
time runs from the contribution's first commit to its tag (or, for an untagged
current contribution, the save time). It can cover multiple cards and omits work
before the first commit; it is neither card elapsed time nor focused effort. See
[contribution data](ARCHITECTURE_CANONICAL.md#commit-subjects-and-contribution-data).

## Define Done and Plan the Slices

- **Goal and constraints:** who will use the outcome, what it enables, scope
  and compatibility requirements. For [investigations](#investigations),
  identify the decision the evidence will inform.
- **Feature flow:** illustrate how the application layers turn a caller's intent
  into an observable outcome. Name the command or query, where applicable, and
  show what crosses each boundary. Mark where the card ends, any future wiring,
  and the operation that can be exercised today. Update the illustration when
  the flow changes.
- **Acceptance evidence:** observable proof of completion. State which outcome
  each check covers and any essential behavior it cannot establish. Choose the
  checks as described in [Prefer Existing Delivery Evidence](#prefer-existing-delivery-evidence).
  For a defect, also state how it escaped detection and name the one automated
  check that will now catch it at the owning boundary. Prefer extending an
  existing test or verification task. If normal delivery would already catch a
  recurrence, say so instead of adding a check. One guard for the failure that
  actually happened is enough; don't add guards for related failures nobody
  has observed.
- **Plan:** make recording and committing the start timestamp the first step
  before substantial work when it has not yet been recorded. Then keep a brief,
  ordered list of remaining independently releasable slices and decisions.
  Each slice must be useful and safe to merge into
  `master` and deploy even if work stops there. Put the next action first and
  note any blocker that affects it. Name the
  observable outcome of each slice and use the same terms as the feature flow
  for operations, owners and boundaries. Include required cross-layer changes
  in the same slice.
- **Execution Log:** append brief entries in the order events happen. Record
  slices that land, findings that change the next action, and decisions that
  change scope, design or validation. For a change of direction, capture what
  prompted it, what was decided and what that means for the work. Link to the
  earlier entry if the decision supersedes it, and link to evidence where useful.

Keep Feature Flow, Plan and Execution Log in that reading order. Use the flow
to show how the feature works across boundaries and the plan to show the order
in which those paths will be delivered and verified. When the design changes,
refresh the flow and plan as affected and log the reason as it happens. Use the
application's architectural vocabulary and bring the relevant part of the flow to
the pre-test design discussion. Before tests, state the current slice's behavior,
owner, design, independent release value, test scenarios and expected failure.

Before designing at a boundary, read the guidance document that owns it (see the
[context index](README.md)) for conventions that govern it. Archived cards
explain past decisions but are not current instructions.

Plan around the existing operation when it can own the behavior. For each API
addition, name its caller and the contract that caller needs. See
[architecture](ARCHITECTURE_CANONICAL.md#commands-and-automatic-work) and
[testing](TESTING.md#choosing-a-test-boundary).

Describe feature incubation in terms of the shared flag being on or off, then
unconditional behavior where relevant. Follow the [application configuration
contract](ARCHITECTURE_CANONICAL.md#build-and-deployment); do not plan named
environment rollout steps or introduce environment-specific feature configuration.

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

State the larger intent, the open question and who owns the decision. Separate
required behavior from cases used to explore the problem. Identify where the
intended audience will use the result, such as an existing design document,
a reproducible example or a follow-up card with enough context to act.

Check the original constraints before interpreting results. Distinguish
observations, inferences and limits. When weighing a demonstrated failure
against an assumed cost, label the assumption and explain which priority
drives the answer. If the answer changes under another plausible priority,
show how or resolve the ambiguity with the owner.

In the card and handoff, distinguish findings from requested recommendations.
Tie advice to the agreed criteria. Record adoption as a decision only when
the decision owner has authorized it.

## Keep the Writing Focused

Write for the next contributor deciding what to build, why, and how to know it
works. Include the product contract, relevant findings, consequential decisions,
delivery slices, evidence and concrete blockers or next actions. Scale detail to
the work; a small feature does not need an exhaustive implementation manual.

Record decisions and their reasons on the card, but never conventions. A rule
later work must follow belongs in its owning guidance document, per
[Maintaining Guidance](README.md#maintaining-guidance). The card links to it.

Omit commentary about writing or reviewing the card: what was rewritten, which
standards were consulted, why headings or filenames were retained, or how the
proposal was modernized. Record the resulting decision and its reason when they
affect the work, rather than narrating the editing process.

Link shared delivery, testing, approval and closeout procedures instead of
restating them. Include task-specific constraints or exceptions where needed.
Include an exact revision in a card or tracked log only when it helps reproduce
evidence or explains a decision that depends on that revision. Use the evidence
issue or run when it already holds that information. Skip follow-up commits
whose sole purpose is to add the SHA of a commit that already contains the work.
Card-only commits that record evidence, decisions or closeout follow the same
[push authorization](../../AGENTS.md#contribution-protocol) as other commits.
Once authorized, don't batch them solely to avoid triggering a release.
Keep each contract or evidence requirement in one place; avoid repeating it in
the goal, plan and acceptance list. Keep execution log entries focused on
outcomes, decisions and evidence that matter to the story. Omit routine activity,
test-pass counts and details already available in linked evidence.

## Keep Cards Independently Deliverable

Prefer one card per independently deliverable outcome. Link related cards for
context rather than maintaining an active umbrella that only duplicates their
status. An umbrella is justified only when it owns a concrete integration or
acceptance outcome that no other card owns; state that outcome explicitly.

Minimize or avoid co-ownership of a card. Give each card a clear primary outcome
and one contributor responsible for carrying its current slice through completion.
That contributor may make all changes needed for the outcome across module and
layer boundaries. Focused investigation or review can help without dividing
implementation into reciprocal handoffs.

Different cards may need the same change on the way to different primary outcomes.
Either contributor may deliver it first; the other reuses the committed change
and records the applicable evidence. Overlap alone does not require exclusive
ownership, a shared prerequisite card, or waiting for the other contributor.
Coordinate concurrent edits when needed, but avoid plans where each card waits
for the other to supply part of its implementation. If that split is unavoidable,
keep the dependent work together under one owner or state a concrete prerequisite
as described below.

Minimize ordered work across cards. A requirement to finish another card first
is a last resort, not the default planning structure. Prefer a smaller useful
outcome, an existing contract, or keeping tightly dependent slices in one card.
Do not introduce speculative abstractions or duplicate implementations merely
to remove an ordering dependency.

When a cross-card prerequisite is unavoidable, name the exact missing capability,
why the outcome cannot safely ship without it, and the observable condition that
unblocks the card. A preferred sequence or shared topic alone is insufficient.
On resume, remove satisfied prerequisites rather than preserving obsolete gates.

## Prefer Existing Delivery Evidence

Choose evidence proportionate to the change and its risks. When normal delivery
would detect a failure, pushed commits, a passing build and a successful
deployment with the site still live are strong completion evidence. Direct
production proof isn't required when tests, configuration, provider guarantees
and delivery results establish the outcome. Use only the signals relevant to the
change: a build-only refactor doesn't acquire a deployment requirement. Record
the relevant health observation, and link existing CI, deployment and health
results where that helps someone find them. Never infer a passing build or a
live site from elapsed time.

Add a check only for an outcome those signals can't establish, such as
authorization boundaries, data correctness, accessibility, visual behavior or
measured performance. Name the gap, and give the check an explicit pass
condition rather than an open-ended review. A live site alone doesn't establish
those outcomes. Don't turn an investigation idea or a stronger possible proof
into a closure requirement without a concrete requirement or risk. Difficulty
getting direct proof is not a reason to extend scope or hold a card open. Keep
optional verification separate from required acceptance, and label inference as
inference.

When a local check stands in for release evidence, make it representative: use
the inputs CI passes (such as `-Pversion`), resolve the task graph CI runs
rather than a focused one, and exercise the artifact the way its consumer does
(extract and run it, install the package). This is the minimum for evidence you
are already claiming. It does not call for more checks, and it does not replace
the post-release observation when one is required.

Surface any check that needs maintainer access or action, provider cooperation,
new instrumentation, special infrastructure or elapsed observation time when
drafting the card. If one appears later, including from a change of direction,
surface it immediately. State the decision it supports, why existing evidence is
insufficient and who can perform it. Resolve material uncertainty about it
during planning.

Evidence needs don't justify provisioning temporary external resources or new
maintained tooling. Use existing capabilities first. Strictly necessary
infrastructure needs a concrete task requirement and explicit authorization. For
proposed scripts, harnesses or automation, apply [tooling purpose and
lifetime](TOOLING_LIFETIME.md): state the recurring
need and owner, or keep the experiment temporary and keep its findings.

Adding production logs and waiting for real traffic is a last resort. Try
existing evidence, targeted checks or a maintainer decision on the support
contract first. Before relying on it, agree with the maintainer on the decision
it will inform, the observation window, and whether expected traffic can supply
enough evidence.

## Resume, Deliver, and Close

1. On resume, inspect Git state, prior commits, tests, and recorded evidence.
   If substantial work has not started, record and commit the start timestamp
   as the first plan step before proceeding. Reuse applicable red/green evidence
   under [Testing](TESTING.md#resuming-an-inherited-implementation); record
   gaps rather than replaying completed work.
2. Deliver each slice by the [AGENTS.md](../../AGENTS.md) protocol. When
   direction changes, revise the Plan, update the Feature Flow if affected and
   append the decision to the Execution Log.
3. After each slice lands, record it, consequential evidence and any remaining
   gaps in the Execution Log, and refresh the Plan so it shows what remains.
4. If paused or blocked, leave the card active with the blocker and next action
   in the Plan and enough context to resume any uncommitted work.
5. Once acceptance evidence is complete, close the card by
   [Closing a Work Card](WORK_CLOSEOUT.md).
