# CPL-89 — Review contribution participation with the work-card closeout protocol

**Work card protocol: 3**

## Goal and constraints

Apply the [closeout review](../context/WORK_CHECKLIST.md#closeout-review) to
[CPL-27 — Show contribution participation by player over time](../work_completed/CPL-27-viz-player-contribution-balance.md).
Keep the component map and test walkthrough on this card and preserve CPL-27
as the record of its original delivery. Fix concrete findings within the
existing participation contract. Give distinct product or architecture changes
their own follow-up.

## Feature Flow

Start with the contributions route and its windowed data query. Trace how
the query results and pair and label selections reach the participation
calculation, and how its daily aggregates reach the chart, tooltip, and values
table. Follow the query boundary into the SDK and GraphQL contract wherever
those handoffs explain which data the feature depends on. Verify where the
counting, identity, local-date, and omission rules are decided.

## Acceptance Evidence

- The component map links to the owners of meaningful changes in CPL-27,
  labels their handoffs, and shows how each is reached. Existing components
  appear where they explain a handoff.
- The test walkthrough uses the same architectural stages. Start with the
  signed-in browser example, then link to exact named tests where the assertions
  explain distinct behavior. Check filter handoff, count and percentage,
  participant identity, and omission and empty states against the examples.
  Record any consequential gap and its disposition.
- The review records any ownership, reachability, or assertion issues that
  change the outcome. In-scope fixes follow the normal slice and validation
  procedure. Refresh the map and walkthrough after those fixes.

## Plan

1. Trace the shipped CPL-27 changes and current callers. Draft the map from
   the diff and the feature path, then draft the walkthrough from the browser
   and component tests and their assertions.
2. Review the map and walkthrough against Coupling's architecture and product
   contract. Resolve in-scope findings and link any distinct follow-up.
3. Finalize the example and archive this card.

## Execution Log

- Selected CPL-27 because the route query, filter handoff, and daily aggregates
  offer several ownership boundaries to trace from a signed-in browser example
  down to focused component tests.
