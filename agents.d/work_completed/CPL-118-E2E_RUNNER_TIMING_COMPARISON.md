# CPL-118 — Compare full E2E runner times

**Work card protocol: 3**

## Time

**Started:** 2026-12-11, about 1:28 p.m. EST, from the first measurement.

**Estimate:** No initial estimate was recorded; the card was requested after the investigation and measurements were underway.

**First completed:** 2026-12-11, about 1:58 p.m. EST, when the comparison and fixture-name fix were committed on `master`.

**Reopened:** 2026-12-11, about 2:04 p.m. EST, to reuse the WDIO signed-in browser. No remaining-work estimate was recorded before this follow-up began.

**Elapsed:** About 55 minutes across both sessions, including browser runs and a short pause. **Focused:** About 25–40 minutes of investigation, implementation, review and measurement coordination.

## Goal and constraints

Compare fresh full-suite WDIO and Playwright runs with WDIO before the shared E2E migration. Keep the comparison honest about different test inventories and revisions, and resolve the duplicate-name failure that prevents representative repeat runs.

## Feature Flow

Question → full Gradle E2E tasks against the local HTTPS stack → repeated wall-clock measurements and test reports → comparison and migration decision input. The shared party-edit scenario creates a disposable party, saves an edited name, waits for it on the party list, and reopens it to verify the saved fields.

## Acceptance evidence

- Three successful, unfiltered, warm runs per runner, with cases, setup differences and failed attempts disclosed.
- The shared party-edit scenario passes when other parties may use its former fixed name; it still verifies the edited fields after reopening. The original shared test had passed with a clean party list, so it did not expose the collision. Its normal E2E execution catches a recurrence when such a party exists.
- Full repository validation and review of the test change.

## Outcome

The shared scenario tolerates other parties using the former fixed name. WDIO reuses its signed-in browser while retaining per-test diagnostics and returning to the party list between scenarios. The measurements inform the separate runner cutover decision.

## Execution Log

- 2026-12-11 — The pre-port baseline is revision `95a8d87`, the parent of the first shared scenario migration. Its suite has 66 cases; current WDIO has 71 and Playwright has 74. Product code, fixtures and cases changed between revisions, so this is a suite comparison, not isolated adapter overhead.
- Initial runs exposed an ambiguous exact-text lookup in both current runners: the historical party-edit test saved a party called “Different name” without disposable cleanup, while the shared scenario also used that fixed name. Its party-list wait found two matches. One pre-port attempt also failed before tests due to a ChromeDriver port collision; a Playwright attempt separately hit a WebSocket handshake 403.
- The shared scenario now derives the edited name from its disposable party's unique ID, retaining the save, wait, reopen and field assertions. Both focused adapters exercised the intended scenario successfully with the historical data present.
- Warm Gradle command times in seconds, including local stack checks and runner startup, with tasks forced to execute and runs sequential: pre-port WDIO **54, 49, 49**; current WDIO **109, 110, 111**; current Playwright **51, 51, 50**. Medians are **49, 110 and 51 seconds**, respectively. The current runners were alternated; the pre-port samples were taken earlier from a temporary source snapshot. These are three samples on one machine, not a reliability study or a controlled adapter-only benchmark. The pre-port first warm run also calculated the task graph; the subsequent runs reused its configuration cache.
- Full `check` passed after the fix. Current Playwright remains an opt-in runner; [CPL-110](../work/CPL-110-PLAYWRIGHT_E2E_CUTOVER.md) owns any cutover decision.
- A temporary probe measured 48.5 seconds across 60 WDIO shared-scenario sign-ins and initial navigations. WDIO now signs in once, invalidates that state before the anonymous flow clears storage, and signs in on the next authenticated entry. It returns to the party list after successful tests to unmount forms; failures retain their page for diagnostics before the next entry resets it. A full-page reset passed but removed the timing benefit; retaining the mounted page caused consecutive pin scenarios to interfere.
- Fresh warm WDIO runs after reuse and the party-list reset took **74, 74 and 75 seconds** for 73 cases, versus the earlier 71-case median of 110 seconds. Two new fixture tests cover reuse and restoration after anonymous browsing. Forcing repeated login made the reuse test fail; omitting invalidation made the restoration test fail. These runs preceded a failure-only diagnostic preservation adjustment; the successful path is unchanged. Full `check` passed with the final change.

## Closeout Review

- **Question → evidence:** The Gradle E2E tasks run the shared scenarios against the local stack. XML reports establish the discovered case counts and failures; Gradle command durations include startup and stack checks. The historical source snapshot differs from current application code and test inventory.
- **Failure → fix:** The existing [party-edit scenario](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PartyAndPinConfigE2ETest.kt) owns the edited name and uses the existing disposable fixture's ID to distinguish it. Its focused WDIO and Playwright runs passed with historical data present, and the subsequent full runs retained the save and reload assertions.
- **Finding → decision:** Current Playwright's 51-second median was less than half current WDIO's 110 seconds in these samples. The pre-port WDIO median was 49 seconds, but different revisions and case counts preclude attributing the gap to the shared adapter alone.
- **Whole-change review:** Reviewed the scenario with Testing and Testmints guidance: the save remains the action, the wait observes the saved name, and the reload checks the edited fields. The change adds no production code or new helper; no further refactor was needed. Three samples per runner are limited evidence about variation and reliability.
- **WDIO reuse:** The authenticated fixture retains the per-test diagnostic lifecycle, reuses the login, and resets the app route between successful scenarios. The fixture tests exercise retained credentials and recovery from anonymous state; the existing consecutive pin scenarios detect the observed form-state interference. Failure-page capture remains ahead of the next entry's reset. Review of the test flow and fixture ownership found no further in-scope refactor.
