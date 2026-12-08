# CPL-101 — Reconstruct timing for existing work cards

**Work card protocol: 3**

## Goal and constraints

Build a best-effort historical record of how long existing work cards took, so
future estimates can draw on evidence. Cover active and completed cards that
predate the [time-recording convention](../context/WORK_CHECKLIST.md#estimate-and-record-time),
using available session records, card history, card-tagged commits and relevant
Digger contribution data. Preserve the original account in archived cards.
Use the findings to add current remaining-work estimates to the other open
cards, without reconstructing their original estimates.

Distinguish observed timestamps and durations from estimates and unknowns. Name
the evidence and endpoints for each measurement; a card's creation, first commit,
last commit, integration, release and closeout are different events. Work is
not complete until it is integrated on `master`, and a push is a separate
milestone unless acceptance requires it. Use coarse units rather than chasing
minute-level precision. Do not invent an initial
estimate, a work start, focused time, or a cause for an unexplained gap. Treat
commit and release intervals as evidence, not automatically as card-level active
time. Identify substantial gaps that are unlikely to be active work or ordinary
short breaks when the records support doing so. Keep sensitive session content
out of tracked results; cite enough to understand and reproduce the finding
without copying private conversation text.

Consider a convention of committing a start-of-work record when a card begins.
Assess whether it provides a useful timestamp given card creation, planning and
actual work can occur at different times, and how it interacts with release and
contribution data. Adopt it in the owning guidance if the evidence supports it.

## Time

- **Initial estimate (2026-12-08, before investigation):** 1–3 focused hours and
  1–3 elapsed days for a first pass across existing cards. This is speculative:
  session availability, the number of cards with usable evidence, and the
  effort to attribute overlapping sessions are unknown. Reassess after sampling.
- **Work started:** 2026-12-08 around 14:15 -05:00, after the timing guidance
  and this card were committed. Focused time and completion are not yet known.
- **Revised estimate (2026-12-08):** roughly 4–8 focused hours and 1–3 elapsed
  days. The 100-card inventory and manual session attribution make the initial
  1–3 hour range optimistic; the available historical data may require another
  revision.
- **Revised estimate (2026-12-08, expanded scope):** roughly 1–2 focused hours
  total and less than a day to 2 days elapsed, assuming timely access. The
  retrospective was faster than the prior estimate because the inventory could
  be gathered mechanically; the added work is a planning pass over 13 open
  cards. The estimates remain low-confidence because comparable complete-card
  measurements are scarce.

## Feature flow

```text
Existing cards → session records, Git history and contribution evidence
  → attributable milestones, gaps and confidence → historical timing records
  → comparable evidence for future work-card estimates
```

The card ends with a documented best-effort retrospective and any justified
guidance changes; it does not change Digger or Coupling's contribution metrics.

## Acceptance evidence

- A representative sample establishes what session and Git evidence is
  available, how it is attributed to a card, and what cannot be recovered.
- Existing in-scope cards are assessed; each has a timing record or an explicit
  unknown with its evidence gap. Records distinguish observed, estimated and
  unknown values, identify endpoints and sources, and preserve substantial
  identifiable gaps. Active cards have partial records rather than invented
  completion times.
- Historical records preserve archived cards' original accounts and make clear
  when their measurement differs from the current start-to-completion and
  focused-time definitions. No retrospective initial estimate is invented.
- The start-of-work commit idea has a recorded decision and rationale; any new
  convention lives in its authoritative guidance.
- Each other open card has a dated estimate for its remaining scope, with
  focused and elapsed time, assumptions and meaningful uncertainty. It is
  labeled as a current estimate, not a historical initial estimate.

## Plan

1. Review the estimates and the whole change for attribution, useful precision,
   integration boundaries and remaining gaps, then close the retrospective.

## Execution Log

- 2026-12-08 — Opened to recover useful historical timing evidence and evaluate
  whether recording the start of work in a commit would improve future data.
- 2026-12-08 — Began sampling. Local Codex session records are available, but a
  text match for a card ID can be a later reference rather than work on that
  card, so attribution requires examining the relevant session and timestamps.
  For CPL-99, the first card-tagged commit and closeout have author timestamps
  roughly three hours apart, not a complete work or focused-time measurement.
  A matching session was later found to concern another card. CPL-98's planning
  and implementation commit author timestamps are about 15 min apart and
  exclude earlier work. Source: local
  session records and `git log` for the card IDs. Next, sample their session
  boundaries and an older card before choosing a record format and estimating
  the remaining effort.
- 2026-12-08 — Inventoried all 100 pre-existing cards in a separate
  [historical timing index](../research/work-card-timing-retrospective.md),
  preserving archived card snapshots. Git subject matching finds 41 cards;
  older naming was inconsistent, and a subject mention is not proof of work.
  Card-file history is available for every card but can contain broad moves or
  later edits. CPL-98's session records a request before its planning and
  implementation commits; even there, elapsed request-to-commit time does not
  establish focused time. Rewritten commits can have different author and
  committer times; preserve the distinction. Some imported transcripts stamp
  historical messages at the import time, so those timestamps cannot establish
  when work occurred.
  Next, inspect attributable sessions and improve the index beyond milestones;
  the baseline alone is not the retrospective's acceptance evidence.
- 2026-12-08 — Recovered original Claude timestamps for CPL-94 and CPL-99,
  including requests and closeout commits, and added further session-backed
  examples. A CPL-70 session gap overlaps card-tagged commits, demonstrating
  that a quiet session alone is not an inactive-card interval. Adopted a
  start-record commit in the work-card guidance: the timestamp on the card owns
  the boundary because rebases can change commit timestamps, and a separate
  release can split Digger's contribution interval. Normal commit checks and
  push authorization still apply.
- 2026-12-08 — The maintainer clarified that completion requires integration
  onto `master`, at minimum; push is a separate milestone unless required by
  acceptance. Updated the time convention and use coarse units. Local master
  reflog entries can show integration even when a commit was later rewritten;
  preserve uncertainty when reflog or other integration evidence is missing.
- 2026-12-08 — Used local `master` reflogs and earlier prompt history to recover
  coarse request-to-closeout intervals for additional cards, including a
  first local integration that was later rebased. CPL-98 supports a rough
  focused-time estimate after excluding its long Gradle wait; most cards do not
  have enough evidence for focused time. Generated Digger's current contribution
  and confirmed it represents the release interval, not the complete card.
  The index covers all 100 pre-existing cards, with explicit unknowns where
  sources cannot support a duration. Next, review the whole change and close.
- 2026-12-08 — The maintainer expanded the scope to estimate remaining work on
  the other open cards using the retrospective as context. These estimates
  describe current remaining scope; they are not reconstructed initial estimates.
- 2026-12-08 — Added low-confidence focused and elapsed ranges to the 13 other
  open cards, with per-card assumptions, expected decisions and applicable
  historical context. The available measurements are mostly partial intervals,
  so they do not yet calibrate those ranges. Open-ended waits and optional
  publication work are identified rather than hidden in a precise deadline.
