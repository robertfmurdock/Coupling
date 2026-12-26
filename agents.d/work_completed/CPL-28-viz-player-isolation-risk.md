# CPL-28 — Explore partner history by player

**Work card protocol: 4**

## Time

Started 2026-12-25 around 22:37 EST and integrated on local master around
23:12 EST, about 35 minutes elapsed. Roughly 15–25 minutes focused, based
on the local session clock, Git history and Gradle reports. The clock advanced
unevenly during discovery, so the split between work and waits is uncertain.
Reusing existing saved groups and dropping speculative scoring reduced scope.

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

[StatisticsPage](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/stats/StatisticsPage.kt)
passes the prerelease flag to [StatisticsPageQuery](../../client/src/commonMain/graphql/queries.graphql).
With the flag off, the party-wide saved spins still supply only IDs.
With it on, the existing list also supplies dates and each group's player
IDs and names. No schema, SDK or contribution changes are required.

[PartyStatistics](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/stats/PartyStatistics.kt)
defaults to Heatmap and offers Partner history when the page supplies the
history list, even if empty. [PartnerHistory](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/stats/PartnerHistory.kt)
shows active players in roster order and saved assignments newest first.
Each other member of a group counts once by ID across the displayed spins.
Current names take precedence, with the latest available snapshot for former
partners. Duplicate names receive numbers in ID order.

## Outcome

RoB approved prerelease only. Choose 5, 10 (default) or 20 recent spins.
The table distinguishes solo assignments from missing entries and makes no
claims about why someone was absent or who worked together after the spin.
The window limits display. Prerelease still loads the full party history.

## Execution Log

- 2026-12-25 — RoB asked to reconsider judgment and recommendations under
  the [collaboration metrics guidance](../context/PERSONA.md#collaboration-metrics-and-team-agency).
  The original score rises with every spin after everyone has paired with
  everyone. Its activity factor also changes when attribution changes, even
  for identical assignments. Neither effect establishes knowledge isolation.
  The proposed sequence replaces the score, risk colors, contribution sizing
  and intervention ranking. Repeats and gaps remain open to interpretation.
- 2026-12-25 — RoB approved trying Partner history as a prerelease
  visualization. A signed-in browser found the existing Statistics controls
  and failed to find Partner history before implementation. The first narrow
  render left player names outside the viewport. Opening the view now scrolls
  it into horizontal view when necessary. The window summary stays above the
  scroll area.

## Visual evidence

[Desktop and narrow captures](https://github.com/robertfmurdock/Coupling/issues/3556)
use the same four synthetic players over eight spins at 1280×900 and 390×844.

## Closeout review

- The signed-in local Chromium probe exercised the query and page together.
  Enter opened the table, Tab reached the scroll area, ArrowRight moved it
  and selecting five spins reduced the columns. Overriding the client flag
  to false before startup removed the button and omitted dates and groups
  from the saved spin response. The existing Heatmap remained available.
- [PartyStatisticsTest](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/stats/PartyStatisticsTest.kt)
  exercises selection and checks exact rows for unordered input, repeated
  partners, a group including a former player, a solo and a missing entry.
  The shorter window test drops an older partner while preserving two players
  named Sam. Empty history and disabled history have separate assertions.
- TestMints, code and design review kept the calculations in the client,
  bounded the label domain to the largest selectable window and checked
  native table headers, keyboard scrolling and long names against Modern Web
  Guidance. The surrounding Statistics page remains wide. Screen reader
  speech was not tested.

## Retro

The useful part of this card was the sequence. Seeing a repeated assignment
beside a group or an unlisted spin gives a team something specific to discuss.
I would keep the contribution data separate. The main question for a trial
is whether people can follow longer sequences comfortably when only a few
columns fit. On a phone the first view fits one spin beside the counts.
