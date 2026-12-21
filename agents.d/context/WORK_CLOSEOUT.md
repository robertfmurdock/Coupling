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

Review one diff covering the first card commit through `HEAD`. Rerun all
applicable [design and skill reviews](WORK_CHECKLIST.md#design-and-skill-reviews)
on that diff, including available simplification and correctness reviews.
Check ownership and data flow against [architecture](ARCHITECTURE_CANONICAL.md)
and [code style](PLAYBOOK_CODE_STYLE.md).

Look across slices for drift in names, redundant decisions, unused helpers,
temporary wiring, obsolete compatibility paths and overlapping or misplaced
tests. Fix in-scope findings through the [normal review and validation process](../../AGENTS.md#test-implement-and-review).
Refresh the review after fixes. Open a follow-up card for distinct work
that warrants separate delivery.

In the closeout review, name the reviews run, what they changed or that they
found nothing, deliberate departures and remaining gaps. Keep it proportionate.
A clean one-slice review can be brief.

For older cards, resolve stale requirements using later delivery evidence
or explicit owner decisions. Label historical gaps. Avoid replaying completed
work or delaying closure for obsolete plans.

## Closeout Review

Use the final Feature Flow as the component map. Walk one ordinary task from
the caller inward, using the same [layer names](ARCHITECTURE_CANONICAL.md)
and order for the implementation and tests. Include only relevant stages.

| Work | Stages |
| --- | --- |
| Mutation | Client → SDK → GraphQL → Command → Repository |
| Build, packaging and release | Trigger (`check`, `release`) → build task → verification → publication → consumer (download route, registry, deployment) |
| CI and automation | Event → workflow job → Gradle entry point → side effect or gate result |
| Infrastructure and policy | Change owner → applied resource → enforced behavior → readback |
| Refactor | Caller → changed boundary → collaborators, plus the tests showing behavior held |
| Investigation | Intent → question → evidence → finding and limits → usable outcome |

**Release state.** For user-visible changes, show what users see with
`ENABLE_PRERELEASE_FEATURES` off. Link the code or test and identify owner
approval for anything promoted.

**Component map.** Use the commits and shipped diff to distinguish new,
extracted, modified and reused components. Link the code. Show who calls
each component, what it decides and what crosses each boundary. Check
reachability off the main path too. When a diagram helps, keep supporting
detail in linked notes and explain shapes or colors with a legend. Never
rely on color alone.

**Test walkthrough.** Start with what someone can accomplish. From the
outermost available test, link each handoff to the named test and explain
what its assertions prove. Read the assertions as you write. Include
consequential empty, limited or failure cases. Keep setup and literal values
only where they explain behavior.

For refactors and investigations, walk through the evidence behind each
claim. Link the [investigation result](WORK_CHECKLIST.md#investigations)
and confirm its audience can use it without the card. Adoption may remain
undecided.

If a handoff is hard to explain, trace it through the code and test before
deciding what to fix. Correct the account, clarify ownership, strengthen
the existing test or fix and verify the behavior where it belongs.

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
