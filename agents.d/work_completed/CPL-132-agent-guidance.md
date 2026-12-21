# CPL-132 — Make Coupling’s agent guidance easier to use

**Work card protocol: 4**

## Goal

Bring useful lessons from ze-great-tools and Squishy into Coupling while
keeping routine work easy to start. An agent should be able to find the
rules for a task, tell what evidence supports a decision and recognize which
decisions still belong to the owner.

## Time

Reconstructed on 2026-12-21 (EST). The review began before the first guidance
commit at 11:24. The local master reflog places the final editorial commit at
11:44. The roughly 20 minutes between commits exclude the initial comparison.
No start or initial estimate was recorded. Total elapsed and focused time
are unknown.

## Feature Flow

[Agent entry point](../../AGENTS.md) → [task index](../context/README.md)
→ relevant playbooks → [work card](../context/WORK_CHECKLIST.md) for a
handoff or multi-commit change → [closeout](../context/WORK_CLOSEOUT.md).

For example, someone investigating a slow statistics page can follow the
browser guide to establish which data rendered, use the testing guide to
decide whether a defect invalidated a comparison, and report the findings
without implying approval to change the product.

## Outcome

The final edit shortened the four documents on the card path by 43%.
The context index now owns task selection, and the final Feature Flow doubles
as the component map at closeout. This continues [CPL-96](CPL-96-SPLIT_CONTEXT_GUIDANCE_BY_TRIGGER.md).
The release, prerelease, validation and cloud access rules still apply.
No application behavior changed.

## Execution Log

- **2026-12-21 · `3b2432367`** — RoB approved lessons from ze-great-tools.
  A rehearsal that published real plugins informed the
  [isolation guidance](../context/AGENT_ENVIRONMENT.md#release-rehearsals).
  Other changes covered recurring test costs, review fixes, durable regression
  tests, Gradle scheduling and the distinction between advice and adoption.
  Card-only pushes now point to the same authorization rule as other pushes.
- **2026-12-21 · `484498722`** — The Squishy review added independent
  expectations for cross-target checks, caller-led interface design and
  guidance for revisiting scenarios and measurements. Protocol 4 added a
  candid retro. Separate logs preserve [owner direction](../direction-log.md),
  [judgment errors](../failure-log.md) and [card observations](../work-card-observations.md).
  The first editorial pass clarified individual passages but left two task
  directories and repeated instructions.
- **2026-12-21 · `836f09699`** — After discussing the accumulated reading
  burden, RoB requested a more aggressive edit. Consolidated the directories,
  shortened planning and closeout, and retained the open-ended retro.
  RoB requested this card after the work was underway, so the first two
  commits predate its ID.

## Closeout Review

The combined review covered all 13 guidance files, with particular attention
to duplicated rules and references that could lose their entry point.
For a [browser measurement](../context/TESTING_BROWSER.md#browser-performance-evidence),
the index still leads to workload evidence and from there to
[interpreting comparisons](../context/TESTING.md#interpreting-test-results).
The editorial pass preserved the specialist headings and removed the
duplicate task directory. No inbound links to that removed heading surfaced.

Word counts compare `484498722` with `836f09699` using whitespace-separated
words. They isolate the final edit from the earlier additions.

| Document | Before | After |
| --- | ---: | ---: |
| AGENTS.md | 1,329 | 649 |
| Context index | 599 | 480 |
| Work checklist | 2,847 | 1,539 |
| Work closeout | 1,304 | 822 |
| **Total** | **6,079** | **3,490** |

The counts establish a reduction in text. Whether contributors find the right
guide more reliably or spend less time maintaining cards remains unmeasured.

## Retro

The second edit was worth doing. The first pass made each new rule sound
reasonable in isolation, which made it easy to miss how much an agent had
to read twice. Reusing the Feature Flow is the change I like most because
it removes a piece of writing as well as a paragraph of instructions.

Writing this card exposed a cost of waiting. I can reconstruct what landed
and why, but I can't tell how much effort the initial comparisons took.
I'd open a card when a review turns into a second implementation slice.
I'd also watch the next few handoffs before asking for another round of
edits. The useful signal will be where someone misses a rule or writes the
same account twice.
