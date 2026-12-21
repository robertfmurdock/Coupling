# Closing a Work Card

Use this guide to close or reopen a card. See the [work checklist](WORK_CHECKLIST.md)
for planning and delivery.

## Close the Card

1. Once acceptance evidence is complete, draft the [closeout review](#closeout-review)
   during the [whole-change refactor pass](#whole-change-refactor-pass).
2. Check that lasting conventions are in their owning guides. Replace the
   remaining plan with a brief outcome, limitations and links to follow-ups.
   Preserve the Execution Log.
3. Write the [retro](#retro). After any resulting fixes, finish the
   [time record](WORK_CHECKLIST.md#estimate-and-record-time).
4. Move the card to `agents.d/work_completed/` and update inbound links.
   For a consolidation, archive the superseded card as a redirect to its
   active owner. If there is a [visual evidence](TESTING_BROWSER.md#record-visual-evidence)
   issue, verify the uploads, update its card link and close it.

## Whole-Change Refactor Pass

Reviews during each slice only see that slice. Before archiving, review the
whole change as one diff, from the card's first commit to `HEAD`, including
earlier slices and their integration points. Then refactor what it shows.

- **Rerun every applicable skill and review on the whole diff**, even if it
  already ran during a slice: `$testmints` and [Testing](TESTING.md) for tests,
  `$gradle-best-practices` for build logic, Modern Web Guidance and the
  [design review](WORK_CHECKLIST.md#design-and-skill-reviews) for UI, and your
  harness's simplification and correctness reviews where available.
- **Check the production design** against [architecture](ARCHITECTURE_CANONICAL.md)
  and [code style](PLAYBOOK_CODE_STYLE.md) for ownership, data flow and
  unnecessary complexity.
- **Look for what only the whole change shows:** helpers, parameters or
  abstractions a later slice made unnecessary; names or patterns that drifted
  between slices; tests that now overlap or sit at the wrong boundary; and
  temporary scaffolding, compatibility paths or wiring left behind.
- **Fix in-scope findings** with the normal slice and validation procedure,
  keeping small fixes with the current card. Open a follow-up card for a
  distinct outcome that warrants separate delivery. Refresh the closeout review
  after any fixes.
- **Record what ran:** list which reviews ran on the whole diff and what they
  changed, or that they found nothing, in the closeout review. Record
  deliberate departures from repo conventions and any remaining gaps.

Keep the pass proportionate. A one-slice card's pass can be brief, and finding
nothing is a valid result. Don't manufacture refactors or widen scope to have
something to report.

When closing older cards, reconcile stale checklist items against subsequent
delivery evidence. Do not replay completed work or keep a card open solely for
obsolete plans or administrative steps. Record the evidence or explicit owner
disposition and archive the card; leave historical gaps labeled accurately.
These closeout rules do not replace the full-check gate for new implementation
slices or authorize pushing or releasing.

## Closeout Review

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
| Investigation | Intent → question → evidence → finding and limits → usable outcome |

For a refactor or investigation, the test walkthrough becomes an evidence
walkthrough: the check or measurement behind each claim.

For an [investigation](WORK_CHECKLIST.md#investigations), link the delivered
result and verify its audience can use it without reading the archived card.
The investigation can close with the question answered and adoption still
undecided.

- **Release state.** For user-visible changes, answer “What will users see
  with `ENABLE_PRERELEASE_FEATURES` disabled?” Link to code or a test that
  demonstrates that behavior. If the change is already visible with the flag
  disabled, identify the owner's approval for promotion.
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

## Retro

Once the review and outcome are complete, briefly tell RoB what you
delivered. Without waiting for a reply, consider the question he might ask.

> How do you feel about where the card ended up?

Write a candid answer in a final `## Retro` section. Take as much or as little
space as you need to reconsider your judgment. If you find another in-scope
fix, validate and review it as usual, then revisit the outcome and retro.

If the tool or process materially helped or hindered delivery, add a
[work card observation](../work-card-observations.md).

## Archived Cards and Reopening

Treat a closed card as a snapshot of the work at closeout. Repair links when
files move while preserving the original account. Give distinct later work its
own card and link it back to the archived card.

Reopen the card when work continues directly after closeout, such as when the
maintainer requests another refactor pass or exploration of a closely related
idea. A maintainer may also explicitly reopen a card later. Move a reopened card
back to `agents.d/work/`, update inbound links, and record why it reopened in the
Execution Log. When it closes again, refresh the outcome, component map, and
test walkthrough to reflect what shipped.
