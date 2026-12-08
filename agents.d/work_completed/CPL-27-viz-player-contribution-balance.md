# CPL-27 — Show contribution participation by player over time

**Work card protocol: 2**

## Goal

Add “Contribution participation” to the existing contributions visualization
route, showing recorded participation over time in count and percentage modes.
Reuse the pair, label and time-window controls and preserve other visualizations.
The view supports comparison with the team's own expectations; counts do not
establish workload, productivity or engagement. Follow the
[collaboration metrics philosophy](../context/PERSONA.md#collaboration-metrics-and-team-agency).

The participation view and its omission-coverage follow-up were delivered
locally. Keyboard access, 200% page zoom, and native table semantics were
verified in the production-built fixture.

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

## Feature Flow

`ContributionVisualizationDataQuery` loads windowed pair reports, the active
and retired roster, and a party report for coverage. The visualization controls
apply pair and label selections. The participation view deduplicates the
filtered records, resolves participant identities, and groups them by local
date. One daily aggregate supplies the stacked chart, tooltip and values table.

## Acceptance Evidence

- Component and signed-in browser tests establish the counting contract,
  filter handoff, both modes, omission disclosures and empty state.
- Production-built desktop and narrow captures establish readability with
  duplicate long names and agreement between the percentage stack and table.
- At actual 200% Chrome page zoom, keyboard input switched to Percentage
  using the native selector's type-ahead, then Tab and Enter opened the
  values table. The mode selector fit within the visible viewport.
- Chrome's accessibility tree exposed the named table, date row header, two
  distinct participant column headers, and percentage cells. This establishes
  the semantics supplied to assistive technology. VoiceOver speech was not observed.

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

- Closeout reviewed the aggregation, filter and rendering boundaries separately
  from their tests. The fixtures would catch double-counted aliases and report
  rows, a changed percentage denominator, or lost pair and label handoff.
  The bounded browser probe established zoom and keyboard reachability without
  adding maintained tooling.

- Partial pair selections now explain how to see the count of records without
  participants. The count still applies only when all available pairs are
  selected. The chart uses the same selected records and the same daily
  denominator. The shared controls keep their narrow stacking so the
  participation selector is reachable from the default visualization.
- Verified that removing contribution deduplication and forcing Count on mode
  change each failed the corresponding existing test. The new partial-selection
  scenario failed on the missing explanation before the change. The chart
  capture uses app-supplied classes passed through Recharts' public props and
  keeps the geometry assertion in the capture fixture.
- The original closure relied on browser accessibility semantics. The spoken
  output check remains distinct. The local VoiceOver probe did not return
  speech and was stopped, restoring the prior off state. The interactive
  browser host was still unavailable on resume.

- The maintainer accepted the native keyboard, zoom, and browser accessibility
  evidence for closeout. Direct VoiceOver confirmation was best effort and
  spoken output remains unverified. Follow the repository's
  [browser interaction evidence guidance](../context/TESTING_BROWSER.md#browser-interaction-evidence).

- A second whole-change review covered the tests, production design and the
  rendered design separately. Unit tests now cover the omission handoff from the
  pair controls: label and pair filtering, a pair present only through
  omissions, and records without participants when all pairs are selected.
  Breaking each of those filters failed the new tests. The aggregation tests
  now name each counting rule separately and assert whole structures.
- A same-name player matched only through an additional email was labeled
  "Name ()". The player ID now qualifies a duplicate name when the primary
  email is blank. The values table caption gained spacing from its disclosure
  ([captures](https://github.com/robertfmurdock/Coupling/issues/3499#issuecomment-7418038238)).
- ID-hashed series hues could land close together, as the fixture's two
  greens did. Series now take `schemeCategory10` colors in roster order by
  player ID, followed by unmatched emails, so filters do not reshuffle
  colors ([captures](https://github.com/robertfmurdock/Coupling/issues/3499#issuecomment-7418332886)).
  The convention now lives in the
  [visualization design conventions](../context/CONTRIBUTION_VISUALIZATIONS.md#design-conventions).
- Remaining gaps and deferred items:
  - Local-time-zone bucketing is untested below midnight boundaries because the
    suite does not fix a non-UTC time zone.
  - The Modern Web Guidance lookup was unavailable in that session. Native
    table, disclosure and select semantics were reviewed against the platform
    behavior instead.
  - The coverage query loads the full party report for the window alongside
    the pair reports on every visualization load. Making the party report the
    single source, with client-side pair matching, would remove the duplicate
    payload and warrants its own card.
  - The capture fixture still drives the page with inline scripts rather than
    a shared page object.

## Visual evidence

[GitHub evidence issue with the verified captures](https://github.com/robertfmurdock/Coupling/issues/3499).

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

The [published follow-up captures](https://github.com/robertfmurdock/Coupling/issues/3499#issuecomment-7414633915)
used the same fixed fixture at 390 × 844
in Chrome 158.0.8127.107. The fixture selected all pairs, then unchecked the
same solo entry for each capture. That selection overrides the default
all-pairs fixture description in the manifests.

| Follow-up capture | Measured viewport and PNG | Run directory |
| --- | --- | --- |
| Partial pairs before | 390 × 844 | `7e7035f3-bcff-4997-9ca1-9ebd597ca771` |
| Partial pairs after | 390 × 844 | `ea88e0c8-99d5-4c9c-964d-1b61acecfa47` |

The [reconstructed historical reference](https://github.com/robertfmurdock/Coupling/issues/3499#issuecomment-7414806187)
uses the pre-feature production code at `601a6c90c` with the same test fixture
and matches the original desktop viewport, browser and theme. The only
checkout changes were the test-only capture files. It was reconstructed after
delivery. Its 1280 × 900 PNG and manifest are in local run directory
`733fc5ef-04d5-48d3-beef-4964bb17870b`.

## Design follow-up

The paired design review kept the chart and its mode selector together in the
contributions palette. Duplicate names now present the qualifier on a secondary
line in the legend and table, with the complete label available to tooltips and
assistive technology. The narrow table review caught clipped percent signs,
so the player columns were narrowed and values kept left-aligned.

The [design evidence](https://github.com/robertfmurdock/Coupling/issues/3499#issuecomment-7415363881)
shows matching before and after captures at 1280 × 900 and 390 × 844. The
reusable `contribution-participation-table` fixture frames the populated rows
at 390 × 844. Horizontally scroll the table to read the second participant's
column. The surrounding page still has its existing narrow header overflow.
