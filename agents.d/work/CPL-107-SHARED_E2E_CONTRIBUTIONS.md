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

1. Inventory the discovered cases, their fixtures, assertions and any chart
   readiness waits.
2. Move them in releasable commits. The WDIO count in `check` stays the same,
   and the Playwright count grows by the cases moved.
3. Apply the same reversible fault on both runners wherever a chart could be
   read before it finished rendering.

## Execution Log
