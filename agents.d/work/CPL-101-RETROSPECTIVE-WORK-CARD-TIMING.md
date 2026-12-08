# CPL-101 — Reconstruct timing for existing work cards

**Work card protocol: 3**

## Goal and constraints

Build a best-effort historical record of how long existing work cards took, so
future estimates can draw on evidence. Cover active and completed cards that
predate the [time-recording convention](../context/WORK_CHECKLIST.md#estimate-and-record-time),
using available session records, card history, card-tagged commits and relevant
Digger contribution data. Preserve the original account in archived cards.

Distinguish observed timestamps and durations from estimates and unknowns. Name
the evidence and endpoints for each measurement; a card's creation, first commit,
last commit, release and closeout are different events. Do not invent an initial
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

## Plan

1. Sample active and completed cards with different histories. Inspect available
   session, Git and contribution evidence; agree on a lightweight record format,
   confidence labels and attribution rules, and revise the estimate if needed.
2. Apply the format across existing cards in independently deliverable batches.
   Record attributable intervals, focused-time estimates where justified,
   substantial gaps and explicit unknowns; preserve historical context.
3. Review the resulting evidence for usefulness in future estimates and decide
   whether a start-of-work commit improves measurement enough to become a norm.
   Update the owning guidance if appropriate, then close out the retrospective.

## Execution Log

- 2026-12-08 — Opened to recover useful historical timing evidence and evaluate
  whether recording the start of work in a commit would improve future data.
