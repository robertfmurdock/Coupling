# Contribution Visualizations Reference

## Purpose

Coupling's contribution visualizations help team leads and teams explore
collaboration patterns and discuss them in context. For interpretation, labels and visual emphasis, follow
the [domain philosophy on collaboration metrics and team agency](PERSONA.md#collaboration-metrics-and-team-agency).

## Architecture Overview

**Primary Libraries:**
- **Nivo Charts** (`@nivo/*`) - Primary charting library for most visualizations
- **Recharts** - Used for statistics page responsive line charts
- **D3** - Custom heatmap rendering with force-directed layouts

**Key Locations:**
- Visualization components: `client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/contribution/`
- Visualization coordinator: `client/src/jsMain/kotlin/com/zegreatrob/coupling/client/contribution/ContributionVisualization.kt`
- Visualization enum and controls: `client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/stats/PairFrequencyControls.kt`
- Statistics page: `client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/stats/PartyStatistics.kt`
- Graphing utilities: `client/components/graphing/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/graphing/`

## Data Model

### Contribution Entity
Location: `libraries/model/src/commonMain/kotlin/com/zegreatrob/coupling/model/Contribution.kt`

**Key Fields:**
- `participantEmails: Set<String>` - Who contributed
- `dateTime: Instant?` - When contribution occurred
- `integrationDateTime: Instant?` - When code was integrated/merged
- `cycleTime: Duration?` - Time from creation to integration
- `ease: Int?` - Story points or efficiency metric
- `storyIds: List<String>` - Ordered story IDs
- `commitCount: Int?` - Number of commits
- `label: String?` - Custom tag for filtering

### ContributionReport
Aggregated metrics for a party or pair:
- `contributions: List<PartyRecord<Contribution>>` - Raw contribution list
- `count: Int` - Total contribution count
- `medianCycleTime: Duration?` - Median cycle time
- `withCycleTimeCount: Int?` - Count with cycle time data
- `contributors: List<Contributor>` - Unique contributors mapped to players

### PairingSet
Historical pair rotation data:
- `date: Instant` - When pairing was assigned
- `pairs: List<PinnedCouplingPair>` - Pairs assigned in this rotation
- `recentTimesPaired: Int` - Computed pairing frequency

### PlayerPair
Statistics for a specific pair:
- `players: List<Player>` - The two (or more) players
- `spinsSinceLastPaired: Int?` - Rotations since last pairing
- `pairAssignmentHistory: List<PairingSet>` - Full pairing history

## Current Visualizations (12 Types)

### Contribution Volume
1. **AllContributionsLineOverTime** - Total contributions over time (line graph)
2. **PairContributionsLineOverTime** - Per-pair contribution trends (multi-line graph)
3. **StoryContributionsOverTime** - Story-based contributions (line graph)
4. **StoryContributionsPercentOverTime** - Percentage contributions by story (line graph)

### Efficiency/Ease Metrics
5. **AllEaseLineOverTime** - Overall ease trends (line graph)
6. **PairEaseLineOverTime** - Ease trends per pair (multi-line graph)
7. **PairEaseHeatmap** - 2D heatmap of ease metrics per pair (Nivo heatmap)
8. **StoryEaseGraph** - Story-based ease visualization (Nivo line chart)

### Cycle Time
9. **MedianCycleTimeBarChart** - Median cycle time per pair (Nivo bar chart)
10. **CycleTimeBoxPlot** - Cycle time distribution (Nivo box plot)

### Pairing Frequency
11. **PairFrequencyHeatmap** - 2D heatmap of pair contribution-record counts (Nivo heatmap); the enum name is historical, and these are not saved pairing occurrences.

### Participation
12. **ContributionParticipation** - Daily recorded participations per person as a stacked count or share (Recharts bar chart), with a daily values table and disclosure of omitted records

### Statistics Page (Separate Route)
- **PlayerHeatmap** - D3-based heatmap of player pairing frequency
- **Recent Pairing Line Chart** - Recharts line showing recent pairing history over time
- **Partner history** (prerelease) - Active players by saved spin, newest first.
  Each other member of the assigned group counts as a partner, including
  former players. Count distinct IDs in the displayed window. Keep solo
  assignments separate from missing entries. Color identifies people.
  See [PartnerHistory](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/stats/PartnerHistory.kt).

### Dashboard build panels

The [contributor module](../../client/widget/README.md#build-contributors-preview)
matches the displayed SHA to the last commit of a contribution. The people
credited can span multiple commits. When no recorded players resolve, use
the reported author and co-authors. Only unique display names get fallback
cards. Use the contribution list’s TiltedCards layout and PlayerCard
size of 30. Let the card margins space adjacent portraits and wrap the
credits. In a short frame the group scales down to fit the angled corners.
PlayerCard owns portrait preferences and proportions.
Keep contributor roles in accessible names. Show Author and Co-author
above text credits and above portraits when the frame has room. The
preview fits cards beside status with GitHub checks below when the report
context and first result fit. The example uses 2×5 cells at compact
density. Reported names remain available through the build status.

## Interactive Features

**Time Windows** (enum: `ContributionWindow`):
- All, Year, HalfYear, Quarter, Month, Week

**Filtering:**
- Pair selector - Filter to specific pairs
- Label filter - Filter contributions by custom tags
- Fake data generator - Test with synthetic data patterns

**Controls:**
- Time window dropdown
- Visualization type dropdown
- Pair multi-select
- Label/tag filter

## Routes

- `/:partyId/contributions` - ContributionOverviewPage (5 most recent)
- `/:partyId/contributions/list` - ContributionListPage (detailed list)
- `/:partyId/contributions/visualization` - ContributionVisualizationPage (interactive charts)
- `/:partyId/statistics` - StatisticsPage (pairing statistics and heatmap)

## GraphQL Queries

**Contribution Queries:**
- `contributionVisualizationDataQuery` - Fetch pair contribution reports with window filtering, the active and retired roster, and a party-wide coverage report used to disclose records the pair reports cannot represent
- `contributionListPageQuery` - Detailed contributions for a period
- `contributionOverviewPageQuery` - Recent contributions (limit 5)

**Statistics Queries:**
- `StatisticsPageQuery` - Pair statistics and pairing history. Only prerelease
  requests dates and group members alongside the party-wide saved spin IDs.
- `partyMedianSpinDurationQuery` - Median time between rotations
- `partySpinsUntilFullRotationQuery` - Spins needed for full rotation
- `partyPairsRecentTimesPairedQuery` - Recent pairing frequency

## Key Metrics Tracked

**Contribution Metrics:**
- Contribution count (raw and over time)
- Cycle time (median and distribution)
- Ease/story points (per contribution, aggregated)
- Commit count
- Contributor participation

**Pairing Metrics:**
- Pairing frequency (how often pairs work together)
- Recent times paired (rolling count)
- Spins since last paired (rotations without this pair)
- Median spin duration (average time between rotations)
- Spins until full rotation (team size - 1, adjusted for even teams)

## Component Patterns

### Adding a New Visualization

1. **Add enum value** to `Visualization` in `PairFrequencyControls.kt`
2. **Create component** in `client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/contribution/`
   - Follow naming: `<VisualizationName>Graph.kt` or `<VisualizationName>Chart.kt`
   - Use Nivo components from `client/components/graphing/src/jsMain/kotlin/.../external/nivo/`
3. **Wire to coordinator** in `ContributionVisualization.kt` - Add `when` branch
4. **Pass data** as `List<Pair<CouplingPair, ContributionReport>>` or aggregated form
5. **Style** following the design conventions below

### Component Props Pattern
```kotlin
external interface MyVisualizationProps : Props {
    var data: List<Pair<CouplingPair, ContributionReport>>
    var window: ContributionWindow
    var spinsUntilFullRotation: Int? // if pairing-related
}
```

### Data Transformation Pattern
Most visualizations need to transform pair contribution data:
```kotlin
private fun transformData(data: List<Pair<CouplingPair, ContributionReport>>): ChartData {
    // Extract contributions
    val allContributions = data.flatMap { it.second.contributions.elements }
    
    // Group/aggregate as needed
    // Convert to chart library format (Nivo, Recharts, D3)
    
    return chartData
}
```

## Testing Approach

**Fake Data Generation:**
- `FakeDataStyle.RandomPairs` - Random pairing patterns
- `FakeDataStyle.RandomPairsWithRandomSolos` - Mix of pairs and solo work
- `FakeDataStyle.StrongPairingTeam` - Consistent strong pairing

**Enable via UI:** Checkbox in PairFrequencyControls enables fake data for development/testing

## Historical Data Storage

- **Contributions:** Stored indefinitely in DynamoDB CONTRIBUTION table
- **Pair Rotations:** All PairingSet records in PAIR_ASSIGNMENTS table
- **Retention:** No automatic purging; complete history available
- **Soft Deletes:** Uses `isDeleted` flag rather than hard deletion

## Common Calculation Utilities

Location: `libraries/action/src/commonMain/kotlin/com/zegreatrob/coupling/action/stats/`

- **MedianSpinDuration** - Median time between consecutive pair assignments
- **SpinsUntilFullRotation** - `numPlayers.ifEvenSubtractOne()`
- **Heatmap Data** - Pairing frequency matrix with visual heat increments
- **PairReport** - Frequency and time since last pairing per pair

## Design Conventions

- **Container size:** 600x600px for most visualizations; content with a
  variable height, such as Contribution participation, keeps the 600px width
  and grows vertically
- **Background:** White with circular border radius (150px); variable-height
  views use 24px so content stays inside the corners
- **Series colors:** Color categorical series (players, pairs, stories) with
  d3 `scaleOrdinal` over `schemeCategory10`, which keeps adjacent and stacked
  series distinct. Assign colors from a stable domain, such as the full roster
  sorted by player ID, rather than from the currently visible series, so a
  series keeps its color when filters or the time window change. Avoid paired
  light/dark schemes for adjacent series and hashed hues, which can land close
  together. Contribution participation follows this. Views that predate it
  should be aligned when they next change: the shared line graph uses
  `schemeCategory10` but colors by visible series index, the cycle-time bars
  use Nivo `pastel1`.
- **Tooltips:** Interactive with player names, dates, metrics
- **Story IDs:** Story charts use exact nonblank IDs,
  count duplicate IDs once per contribution, and keep legacy scalar values
  whole. Volume is divided evenly among a contribution's distinct IDs; the
  ease chart includes the contribution once for each distinct ID. Volume chart
  colors use all stories in the loaded window before pair and label filters;
  changing the time window can change that domain.
- **Legends:** Toggle visibility per series
- **Responsive:** Charts resize to container
