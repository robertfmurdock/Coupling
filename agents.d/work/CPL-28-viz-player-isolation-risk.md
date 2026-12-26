# CPL-28 — Explore partner history by player

**Work card protocol: 4**

## Time

Started 2026-12-25 at approximately 22:37 EST (local session clock).

**Revised remaining-work estimate (2026-12-08; low confidence): 1 day.** This is
a current estimate, not an initial estimate. Assumes the existing data can
establish unique partners and recent new pairings. The risk formula, edge cases
and responsible interpretation need validation; a missing historical data path
could increase the estimate. CPL-27 is only a partial visualization comparison.
The earlier remaining-work range is preserved in Git history.

See the [timing evidence](../research/work-card-timing-retrospective.md); the
available intervals are not calibrated forecasts.

## Goal

Help a team answer “Who was assigned together, and in what order?” A player
might spend three spins with one partner and then three with another, or
alternate between the two. Pair totals alone cannot show the difference.

## Feature Flow

Statistics already shows pair counts, spins since a pair last appeared and
a recent-count chart. Its party-level `pairingSetList` currently requests
only spin IDs. The History page reads the saved groups. Those groups can
identify partners, solo assignments and players missing from a spin.
Contribution records independently describe recorded participation.

## Plan

Review a proposed **Partner history** view on Statistics. Keep the current
page with prerelease features off. With them on, let the team inspect a
window of saved spins in order. Use current players as rows in roster order.
Count distinct partners by ID across the displayed spins. Keep each name
visible in its spin, including former partners and every other member of a
group. Distinguish a solo assignment from no entry. Leave the reason unknown.

Example with the newest saved spin first

| Player | Distinct partners | Spin 4 | Spin 3 | Spin 2 | Spin 1 |
| --- | ---: | --- | --- | --- | --- |
| Alex | 2 | Blair | Blair | Casey | Solo |
| Blair | 1 | Alex | Alex | Solo | No entry |
| Casey | 1 | Solo | No entry | Alex | Solo |

Check repeated partners, duplicate names, short and empty histories, and
lineup changes. Review the page with long names, keyboard navigation and
horizontal scrolling at 1280×900 and 390×844.

## Execution Log

- 2026-12-25 — RoB asked to reconsider judgment and recommendations under
  the [collaboration metrics guidance](../context/PERSONA.md#collaboration-metrics-and-team-agency).
  The original score rises with every spin after everyone has paired with
  everyone. Its activity factor also changes when attribution changes, even
  for identical assignments. Neither effect establishes knowledge isolation.
  The proposed sequence replaces the score, risk colors, contribution sizing
  and intervention ranking. Repeats and gaps remain open to interpretation.
