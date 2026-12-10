# CPL-107 — Move the contribution and statistics E2E tests into shared tests

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 1 day. Covers 10 cases:
`ContributionListPageE2ETest` (1), `ContributionOverviewPageE2ETest` (3),
`ContributionVisualizationPageE2ETest` (4) and `StatisticsE2ETest` (2). The
visualization cases may read rendered chart state. Geometry and readiness can
differ between runners, so they may take longer.

**Started:** 2026-12-10 17:33 EST.

**Completed:** approximately 2026-12-10 17:49 EST, after the final slice was
committed on `master`. **Elapsed:** approximately 16 minutes. **Focused:**
approximately 10–15 minutes, excluding unattended validation waits.

**Reopened:** 2026-12-10 17:52 EST for the owner's test-sensitivity review.
**Remaining estimate (2026-12-10; low confidence):** 2 hours for reversible
browser faults, any focused corrections, both runners and the full gate.
**Completed again:** approximately 17:58 EST after the follow-up slice landed
on `master`. **Total elapsed:** approximately 25 minutes, including about
three minutes between sessions. **Total focused:** approximately 15–20 minutes,
excluding validation waits.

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

The style sweeps check browser errors, the all-contributions empty state has a
specific rendered assertion, and the percentage wait was checked with a delay.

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
- Reopened to check whether the visualization tests pass for the wrong reason.
  Replacing the all-contributions view with a blank branch left the empty-data
  style sweep passing. Some other styles intentionally show an empty container,
  so the sweep is browser-error evidence, not proof of every rendered view.
- Added a focused all-contributions empty-state assertion: it failed on the
  blank branch and passed when restored. Renamed the style sweeps to describe
  their browser-error contract. With the percentage table body withheld for
  800 ms, both runners passed with the existing wait and failed on missing cells
  when the wait was removed. The temporary faults were removed.

## Closeout review

- **Caller → shared boundary:** `check` invokes the WDIO adapter and
  `:e2e:playwrightRun` invokes the Playwright adapter. Both reuse `E2eBrowser`
  and disposable-party fixtures to run the same test bodies and read DOM
  snapshots. This card moved the original WDIO scenarios into four shared
  files; it did not change application behavior or the adapters.
- **Evidence walkthrough:** The [list](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/ContributionListPageE2ETest.kt)
  and [overview](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/ContributionOverviewPageE2ETest.kt)
  tests exercise saved contributions and retired participants; overview also
  checks empty and latest-five summaries. The [visualization](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/ContributionVisualizationPageE2ETest.kt)
  tests exercise percentages, omissions, retired participants and all styles
  with empty or null data. The [statistics](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/StatisticsE2ETest.kt)
  tests check rotation, pair reports and retirement. Both runner reports
  discover all ten cases. The percentage snapshot fault and restoration are
  recorded above.
- **Whole-change review:** Reviewed the combined diff using Testing and
  Testmints for phase clarity and assertion coverage, and architecture and
  code style for ownership and reuse. Removed unused WDIO page objects and
  repaired the archived test link. No application or adapter change was needed.
- **Reopened review:** The new empty-state scenario detects a silent blank view;
  the style sweeps do not establish the rendered output of every style. The
  delayed-table experiment checks the existing wait at the shared browser
  boundary in both runners. Reviewed the follow-up with Testing and Testmints;
  no production or adapter changes were needed.
