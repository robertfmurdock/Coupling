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

### Component map

```mermaid
flowchart LR
    Query["Route query"] -->|pair reports and coverage| Controls["Pair and label filters"]
    Controls -->|selected records| Aggregate("Daily participation")
    Aggregate -->|daily totals| View("Chart and values table")
```

Rounded boxes show components CPL-27 introduced. Square boxes show existing
components it extended. The bullets trace reuse and extraction at the other
boundaries.

- **Client route and query.** CPL-27 reused [ContributionVisualizationPage](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/contribution/ContributionVisualizationPage.kt#L13)
  and extended [ContributionVisualization](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/contribution/ContributionVisualization.kt#L51) and its [GraphQL document](../../client/src/commonMain/graphql/queries.graphql#L145)
  to fetch the roster and party-wide coverage alongside the existing pair reports.
- **GraphQL, server query, and shared model.** The existing [pair report resolver](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/entity/contribution/PairContributionReportResolver.kt#L20)
  still calls [PairContributionQuery](../../server/actionz/src/jsMain/kotlin/com/zegreatrob/coupling/server/action/contribution/PairContributionQuery.kt#L21). CPL-27 moved its pair-matching rule into
  the shared model as [matchesParticipantEmails](../../libraries/model/src/commonMain/kotlin/com/zegreatrob/coupling/model/pairassignmentdocument/CouplingPair.kt#L83) so the server query and
  client omission filters use the same rule.
- **Client controls and view.** CPL-27 extended [PairFrequencyControls](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/stats/PairFrequencyControls.kt#L75)
  to deliver the filtered reports and scoped omission candidates. It adapted
  [ContributionControlPanelFrame](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/stats/ContributionControlPanelFrame.kt#L18) for the view's layout and introduced
  [ContributionParticipationView](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/contribution/ContributionParticipationView.kt#L88) to present one daily history as a chart,
  tooltip, and values table.
- **Client aggregation and chart.** CPL-27 introduced [participationOverTime](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/contribution/ContributionParticipation.kt#L32)
  and [participationColors](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/contribution/ContributionParticipation.kt#L82) for daily totals, participant identity, and
  stable roster colors. The view consumes the existing bar chart through
  [extended Recharts bindings](../../client/components/graphing/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/graphing/external/recharts/External.kt#L49).
- **Browser evidence tooling.** CPL-27 extended the existing [capture fixture](../../e2e/src/jsVisualEvidence/kotlin/com/zegreatrob/coupling/e2e/visual/CaptureFixture.kt#L43)
  with named participation scenarios. CPL-86 later moved fixture ownership
  into [disposable browser parties](../work_completed/CPL-86-AUTHENTICATED_FIXTURE_REUSE.md).

### Test walkthrough

Contribution participation shows **who took part in the team's recorded work
each day**. A teammate can see how many contributions each person participated
in, or view each person's share of that day's recorded participations.

1. **Client route · Read a day.** Open Contribution participation and use the
   daily values table to see how shared and solo work add up.
   [Signed-in report example](../../e2e/src/jsE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/ContributionVisualizationPageE2ETest.kt#L35)
2. **Client controls · Focus on a pair.** Select a pair to see only that pair's
   contributions. The report explains when records with no participants can't
   be assigned to the pair.
   [Pair and label example](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/stats/PairFrequencyControlsTest.kt#L30) · [Missing participants example](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/stats/PairFrequencyControlsTest.kt#L122)
3. **Client view · Switch from counts to shares.** The same people and days
   stay in view. If the records have no contribution dates, the report
   explains why there are no daily values.
   [Switch units example](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/contribution/ContributionParticipationViewTest.kt#L17) · [Empty report example](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/contribution/ContributionParticipationViewTest.kt#L68)
4. **Client aggregation · Count each person once per contribution.** A shared
   contribution gives each participant one count. Daily shares divide those
   counts by the total for the day. Local midnight separates one day from the
   next.
   [Shared contribution example](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/contribution/ContributionParticipationTest.kt#L20) · [Daily share example](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/contribution/ContributionParticipationTest.kt#L57)
   · [Local midnight example](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/contribution/ContributionParticipationTest.kt#L87)

### Review findings

- The signed-in test establishes table values and omission messages. The view
  passes the same daily history and display mode to the chart and table. The
  tooltip formats the chart value with that mode. CPL-27's visual evidence
  covers the rendered chart.
- The intervening-day test demonstrates gap filling with records at local noon.
  The local-midnight example exercises the date boundary with two records on
  the same UTC day. Temporarily substituting UTC collapsed both records into
  one day, which the new assertion caught.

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

## Outcome

CPL-89 delivers a protocol 3 example for contribution participation and a
regression test for local-date bucketing. The review confirmed the existing
production date conversion and the shared chart and table value calculation.
The linked browser example exercises table output, and the original card
retains the visual evidence.

## Execution Log

- Selected CPL-27 because the route query, filter handoff, and daily aggregates
  offer several ownership boundaries to trace from a signed-in browser example
  down to focused component tests.

- Traced the delivery diff to distinguish new implementation, extraction,
  extensions, and reused entry points. The server's pair-matching rule was
  extracted for the client and server to share. Later fixture ownership changes
  belong to CPL-86.
