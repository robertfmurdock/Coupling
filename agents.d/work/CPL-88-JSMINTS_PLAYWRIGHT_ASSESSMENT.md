# CPL-88 — Assess JSMints Playwright as a replacement for WDIO

**Work card protocol: 2**

## Time

**Revised remaining-work estimate (2026-12-08; low confidence): 1 day.** This is
a current estimate, not an initial estimate. Assumes a bounded comparison and
existing WDIO baseline, with no adoption work. The card requires maintainer
agreement before code or an experimental port; approval wait and candidate
compatibility surprises can extend elapsed time. CPL-77 is an investigation
comparison with different dependencies. The earlier remaining-work range is
preserved in Git history.

See the [timing evidence](../research/work-card-timing-retrospective.md); the
available intervals are not calibrated forecasts.

## Goal and constraints

Decide whether switching Coupling's Kotlin/JS end-to-end tests from WebdriverIO
(WDIO) to JSMints Playwright would improve day-to-day debugging, reliability,
or maintenance enough to justify the migration. Preserve test intent and
assertions, local and CI execution, and the evidence needed to investigate
failures. Obtain maintainer agreement on this card before changing any code,
including an experimental port. This card ends with a recommendation and its
evidence. Adoption requires a separate decision.

## Feature Flow

- **Current** — A contributor runs `./gradlew :e2e:e2eRun`, or CI runs
  `./gradlew check`. The E2E task starts against the local Express app over
  HTTPS and uses JSMints' WDIO runner to drive Chrome. Kotlin scenarios use
  Auth0 login and shared page helpers, then report through Gradle, the WDIO
  HTML reporter, and Coupling diagnostics and test logging.
- **Candidate** — A separate JSMints `playwrightRun` task runs the same selected
  Kotlin scenario through Kotlin/JS Node and Mocha against the same app and
  fixtures. The wrapper drives a Chromium page in a browser context and
  produces Gradle results and a trace when a test fails inside the browser
  fixture. Compare the developer experience of both routes.
- **Related consumers** — Browser diagnostic checks, `captureVisualEvidence`,
  and `measureWelcomePerformance` also use WDIO or WebDriver. Inventory their
  contracts and identify what could migrate, what needs an explicit replacement,
  and what would keep WDIO installed. Keep client/component browser tests
  outside the pilot.

## Acceptance evidence

- Every existing WDIO scenario keeps an executable equivalent. Before any
  rollout, inventory the cases actually discovered by Gradle, including
  parameterized cases and existing skips. Map each case to its Playwright
  equivalent and record its setup, business assertions, and any browser
  behavior those assertions depend on. Splitting or combining cases requires
  an explicit mapping that shows where each assertion and input is exercised.
  Any unmapped or unverified case keeps its WDIO coverage in the normal check.
- A compatibility inventory tied to the released JSMints version and Coupling
  consumers. Check selector matching, waits and absence, login and session
  isolation, HTTPS, downloads, dialogs, touch drag/drop, failure diagnostics,
  Gradle filtering and reporting, and browser installation in local and CI
  environments. Distinguish verified behavior, source-based inference, and
  gaps. Account for visual capture and performance measurements independently.
- One existing authenticated scenario run on both stacks with equivalent
  assertions and fixture setup. Compare the helper and build changes and run
  one deliberate failure on each stack. Record whether a developer can identify
  the failing step and inspect application state, browser output, and available
  artifacts. Compare repeat runs for context cleanup and measure setup separately
  from warmed scenario runtime. Use comparable browser, headless mode, and app
  settings where practical and record differences. Treat the runs as a smoke
  comparison with limited evidence about suite-wide reliability.
- A recommendation to migrate incrementally, keep WDIO, or revisit after a
  named gap closes. Recommend migration only if the pilot shows a concrete
  improvement and each required workflow has a credible path to parity or an
  explicitly accepted tradeoff.

## Handling API differences

Keep Kotlin/Testmints scenarios, domain fixtures, and API helpers wherever
their contracts still fit. Translate browser operations in the existing page
helpers and fixtures. Give a shared helper a browser-independent contract
only where both implementations can express the same intent clearly. Keep
runner lifecycle, tracing, and browser-specific interactions with their
respective implementations.

Capture the behavior callers depend on before translating selectors. A WDIO
query that checks immediately for absence needs an explicit observation in
Playwright. A lookup that waits for one result needs a bounded wait and a
uniqueness check. A locator action can use Playwright's auto-waiting when that
matches the scenario. Avoid using the first match to bypass ambiguity. Check
role/name matching, scoped queries, and collection readiness where the caller
depends on them. For downloads, dialogs, and touch interactions, keep the
asserted behavior and use the Playwright operation that exercises it. If a
required operation needs a missing binding, record whether a narrow native
call or an upstream binding is warranted and keep the WDIO case until the
equivalent passes.

In the pilot, register one shared Kotlin/Testmints scenario with both runners.
Keep the setup and assertions in the shared suite and give each runner its
own browser fixture. Add one case in the shared suite and verify both Gradle
tasks discover and execute it without changes to either runner. Introduce the
same controlled regression for both runs and verify that the shared assertion
fails in each. Record the helper changes and whether the scenario remains
readable.

Use shared registration where a few scenario-specific page operations express
the same behavior on both runners. If sharing requires a broad browser
adapter, hides differences in observation or timing, or obscures what the
assertion proves, use small migration batches with explicit case mapping.
Existing WDIO-only cases stay in the normal check until their replacements
have been verified. During any separately approved migration, run
each moved group on both runners before switching its coverage in the normal
check. Demonstrate that the Playwright assertions catch the same relevant
regression for cases where a change in browser semantics could weaken them.
Retire the WDIO suite only once the mapping is complete and the replacement
coverage runs in the normal local and CI checks.

## Plan

1. **Review this card with the maintainer.** Code changes wait for agreement.
2. **Check the installed baseline and released candidate.** Compare Coupling's
   `6.14.41` BOM and WDIO integration with the published Playwright library and
   plugin. Verify artifact alignment and inspect the matching JSMints source
   and consumer fixture. Use the existing WDIO task and available CI evidence.
   Start the case mapping, rank compatibility gaps, and select a small
   authenticated scenario with a shared page helper, Node-side setup, and a
   browser behavior whose semantics differ between the tools.
3. **Run a bounded comparison if the source review supports it.** Exercise
   shared registration for that scenario in an isolated worktree with separate
   runner invocations. Run sequentially against the same local app and existing
   AWS/Auth0 fixture access, with a fresh disposable party per run. Keep the
   experiment out of the normal build. If credentials or browser prerequisites
   block a required run, record the missing evidence before drawing conclusions.
   Probe a second behavior only if it could change the recommendation.
4. **Record the decision and supporting evidence here.** If the recommendation
   is to adopt, outline the first independently releasable migration slice and
   identify which consumers must migrate before removing WDIO.

## Execution Log

- Coupling has WDIO dependencies beyond its E2E suite, including diagnostics,
  visual evidence capture, and the performance harness. A successful scenario
  port alone would leave those consumers to account for. JSMints offers a
  separate Kotlin/JS Playwright library and Gradle plugin, with consumer fixtures
  for incremental operation alongside WDIO.
  [Coupling E2E build](../../e2e/build.gradle.kts) ·
  [Performance harness](../../e2e/performance/measure-welcome.mjs) ·
  [JSMints Playwright guide](https://github.com/robertfmurdock/jsmints/blob/master/PLAYWRIGHT-DESIGN.md) ·
  [Published Gradle plugin](https://plugins.gradle.org/plugin/com.zegreatrob.jsmints.plugins.playwrighttest)
- Parallel coverage can drift when runners have separate copies of the same
  scenario. The pilot will test shared registration before recommending it
  for migration. Explicit case mapping remains the fallback where shared
  helpers would obscure the test contract.
- The JSMints `6.14.41` plugin creates a separate Kotlin/JS compilation and
  discovers Kotlin tests through Mocha. A shared test source directory is a
  plausible way to compile the same annotated cases into both suites. The
  pilot needs to prove discovery because the current Testmints bootstrap
  directly uses WebdriverBrowser, installs a WDIO shim, and deletes parties
  visible to the test account. Share the scenario and assertions with separate
  fixture entry points. Reuse disposable party setup and scope Playwright
  login and assertions to the traced context. The plugin automatically adds
  its run to `check`, so keep the experiment isolated.
  [WDIO bootstrap](../../e2e/src/jsE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/E2eSetup.kt) ·
  [JSMints plugin at 6.14.41](https://github.com/robertfmurdock/jsmints/blob/6.14.41/plugins/plugins/src/main/kotlin/com/zegreatrob/jsmints/plugins/playwrighttest.gradle.kts)
- The maintainer already sees better Playwright reports as a benefit. CI
  currently uploads root `build/test-output/` and the dashboard summary.
  JSMints writes traces under the module's `build/reports/playwright/traces`,
  outside those upload paths. Adoption needs an explicit artifact path and a
  check for failures before tracing starts, such as a failed browser launch.
  Check whether Kotlin/Mocha results also reach Coupling's existing dashboard
  summaries, which depend on the current E2E lifecycle logging.
  [CI workflow](../../.github/workflows/main.yml)
- Moving scenarios alone leaves WDIO in visual evidence capture and the
  welcome performance harness. The latter directly launches WebDriver and uses
  BiDi network events for its reported byte totals. Treat measurement parity
  as a separate decision before removing that dependency. Browser diagnostics
  also consume WDIO session events, with a classic WebDriver fallback. Compare
  the required diagnostic signals with trace contents before retiring it.
  [Performance measurement contract](../../e2e/performance/README.md) ·
  [Diagnostics collector](../../e2e/diagnostics/browser-diagnostics.mjs)
