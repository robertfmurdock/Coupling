# CPL-107 — Move the contribution and statistics E2E tests into shared tests

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 1 day. Covers 10 cases:
`ContributionListPageE2ETest` (1), `ContributionOverviewPageE2ETest` (3),
`ContributionVisualizationPageE2ETest` (4) and `StatisticsE2ETest` (2). The
visualization cases may read rendered chart state. Geometry and readiness can
differ between runners, so they may take longer.

**Started:** 2026-12-10 17:33 EST.

## Goal and constraints

Move these cases to `src/sharedE2eTest`, following
[shared E2E tests](../context/TESTING_BROWSER.md#shared-e2e-tests-and-the-playwright-pilot),
and delete the WDIO originals in the same commit. WDIO keeps running every
case in `check`. Playwright runs them opt-in. Keep assertions on the data and
labels a visualization shows rather than pixel positions, unless the original
case asserts geometry.

## Feature Flow

A contributor runs `check`. The contribution and statistics scenarios run
once through the WDIO adapter. `./gradlew :e2e:playwrightRun` runs the same
test bodies through Playwright.

## Plan and acceptance evidence

1. Complete the visualization slice and its full validation gate.
2. Review the whole migration and close the card.

## Execution Log

- The list case reads participant cards under the week heading; the overview
  cases check empty and populated summaries and retired participants. The four
  visualization cases cover participant percentages and omissions, retired
  participants, and all styles with empty and null-valued data. The statistics
  cases check rotation and pair reports, including retired-player exclusion.
  Chart content needs a bounded readiness check on both runners.
- Moved the contribution-list participant scenario to the shared browser test.
- Moved the overview's empty, summary and retired-participant scenarios to the
  shared browser test.
- Moved the statistics rotation, pair-report and retired-player scenarios to
  the shared browser test.
- Moved the four visualization scenarios. Suppressing the percentage table's
  cells made the shared assertion fail in both WDIO and Playwright; restoring
  the snapshot passed again. The expected WDIO failure produced malformed
  JUnit XML during dashboard collection; a subsequent passing run replaced it.
- Removed the now-unused list, statistics and visualization WDIO page objects.
  The overview page object remains in use by visual-evidence capture.
