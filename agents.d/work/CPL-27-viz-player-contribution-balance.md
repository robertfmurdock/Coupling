# CPL-27 — Show contribution participation by player over time

**Work card protocol: 2**

## Goal

Add “Contribution participation” to the existing contributions visualization
route, showing recorded participation over time in count and percentage modes.
Reuse the pair, label and time-window controls and preserve other visualizations.
The view supports comparison with the team's own expectations; counts do not
establish workload, productivity or engagement. Follow the
[collaboration metrics philosophy](../context/PERSONA.md#collaboration-metrics-and-team-agency).

Status: implemented locally. Manual accessibility acceptance remains open.

## Product Contract

- Apply existing filters, then deduplicate records by contribution ID within the
  party. Each resolved participant counts once per contribution, including when
  multiple recorded emails belong to the same player. Shared contributions count
  for every participant, so total participations can exceed contribution count.
- Percentage is a player's count divided by all participations in that day,
  multiplied by 100. Label it “Share of recorded participations.” For example,
  one contribution with two participants gives each a count of 1 and share of 50%.
  Empty days have zero counts and no percentage value.
- Resolve players using existing email matching and stable player IDs. Keep
  unmatched emails as distinct recorded participants and disambiguate duplicate
  display names. Filter changes must not change a participant's identity.
- Group by `dateTime` in the browser's current time zone, using daily buckets and
  zero counts for intervening days. Disclose records omitted for missing dates
  and records without participants; do not substitute another timestamp.
- Use a stacked chart with stable series order/colors and no smoothing that
  implies fractional daily activity. Include explicit units, a short explanation
  of counting/date semantics, and a clear empty state.
- Provide the same labels and values in an accessible structured view using the
  same aggregates. Use labeled native controls for mode selection and an
  informational legend. Preserve desktop placement and keep the new view usable
  at narrow widths and zoom.

## Implementation Starting Points

The existing pair and label controls select pair-report records. The client
deduplicates them and resolves emails against active and retired players. Daily
aggregates supply the stacked chart and the structured values. The route uses
existing GraphQL fields for the roster and party report; no schema change is
needed.

- `ContributionVisualization.kt` maps query results and selects the view. Its
  `allContributions()` flattens reports without deduplication; the mapper leaves
  `contributors` empty. Obtain player identities independently of filtered records.
- `PairFrequencyControls.kt` owns filters, selection and the chart host.
- `StoryContributionGraph.kt` already uses Recharts stacked areas;
  `ContributionsByDate.kt` supplies local-date grouping. Reuse these capabilities,
  keeping participation aggregation separate from chart-library objects. The
  story chart's allocation rules do not apply here.

These files are under the existing client contribution and component boundaries;
no new chart dependency or shared aggregation framework is needed.

## Delivery Slice

One contributor delivers the selectable view, both modes and accessible values
as one useful slice under [AGENTS.md](../../AGENTS.md).

1. Confirm query coverage, report overlap and window bounds against adjacent tests.
2. Establish failing aggregation/component scenarios for shared contributions,
   duplicate reports, aliases, unmatched participants, duplicate names, missing
   dates/participants, empty data and gaps. Assert exact counts and percentages.
   Cover filter changes and mode selection through the owning composition.
3. Wire filtered distinct records and player identities into daily aggregates,
   then render the chart and structured values. Keep any necessary host changes
   scoped to this view.

Start component assertions in `:client:components:jsTest`; use
`:client:jsBrowserTest` for geometry or chart behavior requiring a browser.
Follow [Testing](../context/TESTING.md) and consult Modern Web Guidance before UI
implementation. Full validation and closeout follow the
[work-card protocol](../context/WORK_CHECKLIST.md).

## Acceptance Evidence

- Fixture results establish the product contract, and rendered chart/structured
  values agree after filters or mode changes.
- A populated production-built browser view demonstrates route selection, both
  modes, readable labels and empty/coverage states. Verify reachability at a
  measured narrow viewport and 200% zoom with long and duplicate player names.
- Verify native keyboard operation and interpretation of structured values with
  assistive technology; record browser/OS, fixture conditions and any gaps.
- Retain before/after captures under the shared
  [visual evidence protocol](../context/WORK_CHECKLIST.md#record-visual-evidence),
  plus validation results and implementation SHA.

## Execution log

- Pair reports match every recorded email to the selected group and every player
  in that group to a recorded email. They cannot represent records without
  participants, and bounded pair reports exclude records missing a contribution
  date. The party report supplies omissions for the selected window and label.
  Missing-date records with participants match selected groups using the same
  predicate as the server. Records without participants are included in the
  coverage count when all available groups are selected. Bounded coverage is
  limited to what the repository returns for that window; undated records with
  no integration date are available in **All**. Integration dates never supply
  chart buckets.
- Active and retired players supply stable IDs and aliases. The pair response
  also contains synthetic players for unmatched emails, so it cannot by itself
  serve as the roster. Count and percentage modes use the same daily values
  for the stacked chart, tooltip and table.
- The narrow browser fixture exposed that the usual side-by-side controls put
  the visualization selector outside a 390 px viewport. Stack the controls at
  narrow widths, and give the values table a keyboard-scrollable region with
  columns wide enough for duplicate names and email qualifiers.
- Render bars without an animation so a mode change shows the same current
  totals in the chart and the table. The browser capture checks that both
  populated percentage stacks reach the top of the 100% axis.

## Visual evidence

Production-built local app, Chrome 158.0.8127.107 on macOS. The fixture used
All time, all pairs, two players with the same long name, a day with no
participations, and one record for each omission reason. The keyboard opened
the daily values table. Each populated stack reached 100% and the table showed
66.67% and 33.33%, reversed on the second populated date.

Local capture directories under `e2e/build/reports/visual-evidence/` contain the
paired PNG and manifest.

| Capture | Measured viewport and PNG | Run directory |
| --- | --- | --- |
| Pair frequency reference | 1280 × 900 | `8b338a1d-78b6-40bc-b309-f0e4f90aaa81` |
| Participation desktop | 1280 × 900 | `0d01dbac-91ff-4eaa-9d51-dedda1bf1d14` |
| Participation narrow | 390 × 844 | `101de004-285c-4e2f-bd5f-cd1b15aa703a` |

The reference shows the existing visualization with the same fixture in the
working build based on `601a6c90c`. The narrow chart and controls fit the
viewport, and the table has its own horizontal scrolling region. The surrounding
page header still extends beyond the narrow viewport.

## Remaining acceptance

Verify the mode selector and table with a screen reader and at real browser
200% zoom. Keep this card open until those checks and the shared visual evidence
closeout are complete.
