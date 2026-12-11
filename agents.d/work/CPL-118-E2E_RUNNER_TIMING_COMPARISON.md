# CPL-118 — Compare full E2E runner times

**Work card protocol: 3**

## Time

**Started:** 2026-12-11, about 1:28 p.m. EST, from the first measurement.

**Estimate:** No initial estimate was recorded; the card was requested after the investigation and measurements were underway.

## Goal and constraints

Compare fresh full-suite WDIO and Playwright runs with WDIO before the shared E2E migration. Keep the comparison honest about different test inventories and revisions, and resolve the duplicate-name failure that prevents representative repeat runs.

## Feature Flow

Question → full Gradle E2E tasks against the local HTTPS stack → repeated wall-clock measurements and test reports → comparison and migration decision input. The shared party-edit scenario creates a disposable party, saves an edited name, waits for it on the party list, and reopens it to verify the saved fields.

## Acceptance evidence

- Three successful, unfiltered, warm runs per runner, with cases, setup differences and failed attempts disclosed.
- The shared party-edit scenario passes when other parties may use its former fixed name; it still verifies the edited fields after reopening. The original shared test had passed with a clean party list, so it did not expose the collision. Its normal E2E execution catches a recurrence when such a party exists.
- Full repository validation and review of the test change.

## Plan

- Commit the tested scenario fix with this record; complete the closeout review and archive the card.

## Execution Log

- 2026-12-11 — The pre-port baseline is revision `95a8d87`, the parent of the first shared scenario migration. Its suite has 66 cases; current WDIO has 71 and Playwright has 74. Product code, fixtures and cases changed between revisions, so this is a suite comparison, not isolated adapter overhead.
- Initial runs exposed an ambiguous exact-text lookup in both current runners: the historical party-edit test saved a party called “Different name” without disposable cleanup, while the shared scenario also used that fixed name. Its party-list wait found two matches. One pre-port attempt also failed before tests due to a ChromeDriver port collision; a Playwright attempt separately hit a WebSocket handshake 403.
- The shared scenario now derives the edited name from its disposable party's unique ID, retaining the save, wait, reopen and field assertions. Both focused adapters exercised the intended scenario successfully with the historical data present.
- Warm Gradle command times in seconds, including local stack checks and runner startup, with tasks forced to execute and runs sequential: pre-port WDIO **54, 49, 49**; current WDIO **109, 110, 111**; current Playwright **51, 51, 50**. Medians are **49, 110 and 51 seconds**, respectively. The current runners were alternated; the pre-port samples were taken earlier from a temporary source snapshot. These are three samples on one machine, not a reliability study or a controlled adapter-only benchmark. The pre-port first warm run also calculated the task graph; the subsequent runs reused its configuration cache.
- Full `check` passed after the fix. Current Playwright remains an opt-in runner; [CPL-110](CPL-110-PLAYWRIGHT_E2E_CUTOVER.md) owns any cutover decision.
