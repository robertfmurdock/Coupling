# Work Cards and Safe Slices

Use a card for multi-commit work or handoffs; declare a single-slice design in the
conversation. Follow [AGENTS.md](../../AGENTS.md) for delivery and validation.

## Open a Card

Create `agents.d/work/CPL-N-<description>.md` with title
`# CPL-N — Specific outcome`. New or substantively revised cards put
`**Work card protocol: 3**` below the title. Protocol 3 adds the closeout
review and snapshot rules. Apply it when closing an active card, including a
reopened card. Preserve the recorded protocol version on closed snapshots.
Allocate above the highest number in `work/` and `work_completed/`; coordinate
with other contributors. Keep the ID and filename when moving the card.

## Define Done and Plan the Slices

- **Goal and constraints:** outcome, scope, and compatibility requirements.
- **Feature flow:** illustrate how the application layers turn a caller's intent
  into an observable outcome. Name the command or query, where applicable, and
  show what crosses each boundary. Mark where the card ends, any future wiring,
  and the operation that can be exercised today. Update the illustration when
  the flow changes.
- **Acceptance evidence:** observable proof of completion, favoring objective
  checks already produced by normal delivery. State which outcome each check
  covers and any essential behavior it cannot establish. Choose evidence
  proportionate to the requested change and its risks; direct production proof
  is not automatically required when existing tests, configuration, provider
  guarantees and delivery results sufficiently establish the outcome.
  For a defect, also state how it escaped detection and name the one automated
  check that will now catch it at the owning boundary. Prefer extending an
  existing test or verification task. If normal delivery would already catch a
  recurrence, say so instead of adding a check. One guard for the failure that
  actually happened is enough; don't add guards for related failures nobody
  has observed.
- **Plan:** keep a brief, ordered list of remaining independently releasable
  slices and decisions. Each slice must be useful and safe to merge into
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

Evidence requirements do not justify provisioning temporary external resources.
Use existing capabilities first; any strictly necessary new infrastructure needs
a concrete task requirement and explicit authorization. Do not turn an evidence
gap into a provisioning prerequisite.

Evidence requirements do not authorize new maintained tooling. Apply
[tooling purpose and lifetime](GRADLE_PLAYBOOK.md#tooling-purpose-and-lifetime)
when a slice proposes investigation scripts, harnesses or automation; state the
recurring need and owner, or keep the experiment temporary and retain findings.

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
- Review tests separately using [Testing](TESTING.md) and `$testmints` when
  installed. Check that consequential assertions detect plausible regressions
  at the boundary that owns the behavior.
- For Gradle build logic, review the affected setup with
  `$gradle-best-practices`. For web UI, consult Modern Web Guidance before
  editing and check the rendered result against the applicable guidance.
  Use the corresponding repository playbooks and record decisions, accepted
  tradeoffs, or remaining gaps that affect delivery.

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
Card-only commits that record evidence, decisions or closeout are normal. Push
them like any other commit; releases are cheap, so don't hold or batch them to
avoid triggering one.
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

Assess feasibility when drafting acceptance evidence. Surface any check that
needs maintainer access or action, provider cooperation, new instrumentation,
special infrastructure, or elapsed observation time in the initial card and
planning discussion. State what decision the check supports, why existing
evidence is insufficient, and who can perform it. If a dependency becomes
apparent later, surface it immediately rather than leaving it for closeout.

Do not promote an investigation idea or stronger possible proof into a closure
requirement without a concrete requirement or risk that warrants it. Prefer
existing evidence and clearly labeled inference where adequate. Keep optional
verification separate from required acceptance; difficulty obtaining direct
proof alone is not a reason to extend scope or hold a card open. Resolve
material uncertainty about a necessary maintainer check during planning.

Treat adding or changing production logs and then waiting for real traffic as
a last resort. Use existing evidence, targeted checks, or a maintainer decision
on the support contract first. Before implementing any approach that requires
a meaningful real-time observation window after a logging change, agree with
the maintainer on the decision it will inform, the observation window, and
whether expected traffic can supply enough evidence.

For changes whose failures would be detected by normal delivery, pushed
implementation commits, a passing build for those commits, and a successful
deployment with the site still live are strong completion evidence. Prefer
existing CI, deployment and health results. Record the relevant health
observation and link to existing evidence when that helps someone find it.
Use only the signals relevant to the change: a build-only refactor need not
acquire a deployment requirement. Never infer a passing build or live site
merely from elapsed time.

When a local check stands in for release evidence, make it representative:
use the inputs CI passes (such as `-Pversion`), resolve the task graph CI runs
rather than a focused one, and exercise the artifact the way its consumer does
(extract and run it, install the package). This is the minimum for evidence
you are already claiming. It does not call for more checks, and it does not
replace the post-release observation when one is required.

Define additional acceptance checks only for outcomes those signals cannot
establish, such as authorization boundaries, data correctness, accessibility,
visual behavior or measured performance. Name that gap concretely. A live site
alone does not establish those outcomes. Prefer a bounded check with an explicit
pass condition over an open-ended review or investigation.

When closing older cards, reconcile stale checklist items against subsequent
delivery evidence. Do not replay completed work or keep a card open solely for
obsolete plans or administrative steps. Record the evidence or explicit owner
disposition and archive the card; leave historical gaps labeled accurately.
These closeout rules do not replace the full-check gate for new implementation
slices or authorize pushing or releasing.

## Record Visual Evidence

Capture affected states before visual edits. For a confirmed visual change, open
one GitHub issue with the card ID and card link, then link it under **Visual
evidence** on the card. Reuse that issue for every visual slice. No visible change
means no evidence issue or screenshot pair is required.

Use `gh` to create, update, and close issues. Upload labeled captures with the
CLI’s attachment support, for example:

```sh
gh issue comment <issue-number> --body 'Implementation: <commit-sha>' \
  --attach './before.png#Before — desktop' \
  --attach './after.png#After — desktop'
```

Record the source revision in the evidence issue when it identifies what was
captured. Record actual image and viewport dimensions. A requested window size
does not prove the viewport size. Match viewport, theme, and sample data
where practical; disclose differences. Add clips when motion or timing matters.
Verify uploaded attachments before closing the issue. Use the opt-in
[`captureVisualEvidence` task](../../e2e/visual-evidence/README.md) for named local
fixtures, labeled PNGs and manifests with measured viewport/image dimensions.

## Resume, Deliver, and Close

1. On resume, inspect Git state, prior commits, tests, and recorded evidence.
   Reuse applicable red/green evidence under [Testing](TESTING.md#resuming-an-inherited-implementation);
   record gaps rather than replaying completed work.
2. State the slice plan before tests and the implementation approach after the
   expected failure, before production edits. When direction changes, revise the
   Plan, update the Feature Flow if affected and append the decision to the
   Execution Log.
3. Review tests and production design separately, resolve findings, pass
   `./gradlew check`, and commit before starting another slice. Record the landed
   slice, consequential evidence and any remaining gaps in the Execution Log.
   Refresh the Plan so it shows what remains.
4. If paused or blocked, leave the card active with the blocker and next action
   in the Plan and enough context to resume any uncommitted work.
5. Once acceptance evidence is complete, review and refactor the whole change
   before archiving, including earlier slices and their integration points.
   Apply the relevant repository guidance and skills for the affected areas.
   Use [architecture](ARCHITECTURE_CANONICAL.md) and
   [code style](PLAYBOOK_CODE_STYLE.md) to check ownership, data flow, and
   unnecessary complexity. Draft the [closeout review](#closeout-review) as
   part of this pass. Complete the applicable
   [design and skill reviews](#design-and-skill-reviews) before archiving.
6. Make warranted simplifications and fix in-scope gaps during closeout.
   Check that any convention or invariant the work established now lives in
   its owning guidance document, not only on the card. Keep
   small fixes with the current card and use the normal slice and validation
   procedure for changes. Open a follow-up card for a distinct outcome that
   warrants separate delivery. Refresh the closeout review after any fixes.
   At closeout, replace the remaining-work plan with
   a brief outcome and any remaining scope or linked follow-ups. Preserve the
   Execution Log so the archived card still explains how the work unfolded.
7. Once the review and any resulting fixes are complete, move the card to `agents.d/work_completed/`
   and update inbound links. Verify visual uploads, update the issue’s card link,
   and close the issue. For consolidation, move the
   superseded card there as a redirect to its active owner. Push or release only
   with user authorization.

### Closeout Review

Use the same [architectural layer names](ARCHITECTURE_CANONICAL.md) and
outside-in order in both the final Feature Flow and the test walkthrough. A
typical mutation may pass through Client → SDK → GraphQL → Command → Repository.
Show the layers the operation actually uses. Keep the review proportionate to
the change.

For work that isn't a feature path, use these stage sequences in place of
application layers, in the same outside-in order:

| Work | Stages |
| --- | --- |
| Build, packaging and release | Trigger (`check`, `release`) → build task → verification → publication → consumer (download route, registry, deployment) |
| CI and automation | Event → workflow job → Gradle entry point → side effect or gate result |
| Infrastructure and policy | Change owner → applied resource → enforced behavior → readback |
| Refactor | Caller → changed boundary → collaborators, plus the tests showing behavior held |
| Investigation | Question → evidence source → measurement → finding → decision or follow-up |

For a refactor or investigation, the test walkthrough becomes an evidence
walkthrough: the check or measurement behind each claim.

- **Component map.** Expand the Feature Flow with the meaningful components
  added or materially changed by the card. Say what the card introduced,
  extracted from existing code, or changed in place. Identify reused components
  wherever they explain a handoff. Use the delivery commits and shipped diff
  to establish provenance, especially when reviewing past work. Link to the
  code and name each component's responsibility and its callers, triggers, or
  collaborators. Describe what each handoff carries. Review changes off the
  main path for reachability as well.
- **Visual overview.** Use a small diagram when it makes the main path easier
  to see. Keep the main stages and handoffs in the diagram and put supporting
  branches and provenance detail in the linked bullets. When provenance helps
  readers scan the diagram, use a simple distinction such as rounded boxes
  for introduced components and square boxes for extended components. Explain
  the distinction in a short legend and use labels or shapes alongside any
  color.
- **Test walkthrough.** Open with what someone can accomplish or learn from
  the feature. Start with the outermost available test of ordinary use and
  carry one question or task inward through the layers. Aim for one short
  bullet per handoff. Lead with the caller's intent, say what the assertion
  proves, and link to the exact named test. Keep setup details and literal
  expected values only where they explain the behavior. Include consequential
  empty, limited, or failure cases where they arise in the story. Read the
  assertions while drafting so each example supports the behavior attributed
  to it.

While drafting, verify that meaningful additions have a supported use, decisions
live at the boundaries the repo assigns them to, and test assertions support the
behavior the card claims. If the map or walkthrough is hard to reconcile with
the code, trace the handoff or read the test from setup through verification.
Check whether the write-up needs correction or whether the code obscures a
responsibility the reader needs to understand. Use
[code style](PLAYBOOK_CODE_STYLE.md), [Testing](TESTING.md), and
`$testmints` when installed to assess naming, boundaries, test phases, and
assertions. If production code obscures ownership or makes a handoff needlessly
hard to follow, consider a focused refactor at that boundary. When an example
buries the behavior or its assertions miss the claimed outcome, look first for
a focused improvement to the existing test. When a test exposes a product
contract gap, fix the behavior at its owning boundary and verify it there.
Fix warranted in-scope findings before archiving and refresh the review after
the fix. Record the reason for deliberate departures from repo conventions and
any remaining gaps.

### Archived Cards and Reopening

Treat a closed card as a snapshot of the work at closeout. Repair links when
files move while preserving the original account. Give distinct later work its
own card and link it back to the archived card.

Reopen the card when work continues directly after closeout, such as when the
maintainer requests another refactor pass or exploration of a closely related
idea. A maintainer may also explicitly reopen a card later. Move a reopened card
back to `agents.d/work/`, update inbound links, and record why it reopened in the
Execution Log. When it closes again, refresh the outcome, component map, and
test walkthrough to reflect what shipped.
