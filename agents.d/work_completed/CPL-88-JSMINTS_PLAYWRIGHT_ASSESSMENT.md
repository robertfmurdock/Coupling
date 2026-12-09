# CPL-88 — Assess JSMints Playwright as a replacement for WDIO

**Work card protocol: 3**

## Time

**Started:** 2026-12-07, about 10:20 a.m. EST, based on the planning commit.
**Completed:** 2026-12-09, about 6:30 p.m. EST, based on local integration.

**Elapsed:** About two days and eight hours. The card waited between the initial
plan and the December 9 implementation session, with a further pause before
closeout that afternoon. The earlier work boundaries are approximate.

**Focused:** About 30–60 minutes of active investigation, pilot work, and
closeout. The initial planning effort is harder to estimate from Git history.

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
  fixtures. The pilot runs only when explicitly enabled on `master`. The
  wrapper drives a Chromium page in a browser context and produces Gradle
  results and a trace when a test fails inside the browser fixture. Compare
  the developer experience of both routes.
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

## Outcome

Keep WDIO in ordinary `check` and retain the opt-in pilot on `master`.
Revisit migration when authenticated traces can be shared with credentials
removed and the browser warning policy and CI reporting have a verified
replacement. The richer trace is a concrete debugging improvement, but its
current output cannot replace the sanitized WDIO bundle. Candidate CI
installation, touch interactions, and the remaining per-case mapping are
still open. Visual evidence capture and welcome performance measurements
continue to rely on WDIO or WebDriver and need their own adoption decision.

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
  its run to `check`, so gate the plugin behind the pilot opt-in.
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
- Matched the published Maven Central Playwright module and Gradle Plugin
  Portal marker to Coupling's JSMints BOM at 6.14.41. Published metadata
  also aligns the Kotlin Gradle plugin and JS library with Coupling at 2.4.21.
  The GitHub release tag resolves to `6feb6dd459e57d4775f7b3b7d156cfb9658dac`.
  The tagged JSMints consumer fixture exercises CommonJS through the source
  composite, so Coupling still needs a smoke run against the published artifacts.
  [Library metadata](https://repo.maven.apache.org/maven2/com/zegreatrob/jsmints/playwright/6.14.41/playwright-6.14.41.module) ·
  [Plugin marker](https://plugins.gradle.org/plugin/com.zegreatrob.jsmints.plugins.playwrighttest/6.14.41) ·
  [Tagged consumer guide](https://github.com/robertfmurdock/jsmints/blob/6.14.41/PLAYWRIGHT-DESIGN.md)
- The existing local WDIO XML report from December 9 lists 66 executed cases
  (59 browser scenarios and seven Node fixture/policy checks), with zero
  failures or reported skips. Four older drag/drop cases in
  `PrepareToSpinPageE2ETest` have commented-out test annotations and are
  outside the discovered set. This is a baseline snapshot. Full per-case
  mapping, including any parameter variants, remains a rollout requirement.
  The matching dependency update CI build also ran `:e2e:e2eRun` and passed.
  [CI baseline](https://github.com/robertfmurdock/Coupling/actions/runs/48344148346)

### Compatibility findings from the tagged source

| Contract | Evidence and remaining Coupling check |
| --- | --- |
| Query matching and readiness | The JSMints fixture exercises immediate, optional, and bounded queries, including duplicate matches and ordered collections. Verify the Coupling selectors and wait conditions because Playwright and Testing Library normalize and match names differently. |
| Auth0 and session isolation | The plugin reuses the browser by default and the fixture creates a fresh context per scenario. Verify Auth0 login, session-storage settings and cleanup in that context. Keep the account-wide WDIO cleanup out of the pilot and use an owned disposable party per run. |
| Local HTTPS | Native context options allow a browser-only local TLS exception. Node-side fixture calls need their own trust setup. The upstream public HTTPS check is evidence for Node fetch with ordinary certificate verification. |
| Downloads and dialogs | The bindings expose native handles for operations beyond the typed wrapper. The client-log export case checks reload persistence and the UI download status. Preserve those assertions and verify native download events where file behavior is part of the contract. Handle the spin dialog explicitly where WDIO dismisses it. |
| Touch drag/drop | WDIO sends a touch pointer sequence. A Playwright replacement needs a real touch sequence with equivalent movement and drop effects. This is a coverage gate for the two active touch cases. |
| Filtering and reporting | The underlying Kotlin Mocha test task owns discovery, filters and standard reports. Verify shared test registration and selective runs in Coupling. Traces cover failures inside the browser fixture. Check startup failures, browser warning policy and dashboard event collection separately. Inspect whether Auth0 cache seeding or authenticated requests appear in the trace before enabling CI uploads. |
| Browser provisioning | The plugin installs engines through the resolved npm CLI. Linux system dependencies need explicit provisioning. Verify both local installation and CI caching and upload before adopting. |

The first pilot candidate is `showsTheRetiredPlayers`. Keep the SDK setup
(four players, three retired) and both assertions (exact retired-player
names in order and matching party name). The shared page operations should
open the retired-player route and read the cards and party title. Each runner
must wait for the list to be ready before reading it. Both runners should
fail the same list assertion when an active player's name is included in the
expected list. Retain the existing WDIO coverage during the experiment.

The maintainer chose to run the reversible pilot on `master` with the
Playwright task excluded from ordinary `check`.

### Published runner smoke

Run the opt-in pilot with `./gradlew :e2e:playwrightRun`. To filter
a case, use the underlying task, for example
`./gradlew :e2e:jsNodePlaywrightTest --tests '*opensTheLocalExpressHealthEndpointOverHttps*'`.
The published 6.14.41 plugin and library resolved with Playwright 1.65.1.
Chromium reached the local Express health endpoint through Caddy. The pilot
browser context accepts the local HTTPS certificate. The normal check still
schedules WDIO and linting, and resolves the shared npm lock without running
the Playwright browser installer or test task.

Expecting HTTP 201 instead of 200 made the selected Kotlin assertion fail
and report both values in the Gradle result. The test output named a local
trace ZIP with browser commands, network events and screenshots. The health
endpoint uses no Auth0 state. Authenticated trace contents and WDIO comparison
remain to be verified.

### Authenticated comparison

- Run `./gradlew :e2e:playwrightRun` for the Playwright smoke and both shared
  authenticated cases. Run
  `./gradlew -PcouplingPlaywrightPilot :e2e:e2eRun --tests InThePilot` for the
  same shared cases under WDIO. A successful filtered Playwright command can
  discover zero tests, so confirm the intended names in its Gradle XML.
- The shared registration adds the empty retired-player list alongside the
  original four-player example. Both runners discovered both cases without a
  runner edit for the new case. Each run creates and deletes its own party.
  Both verify the exact ordered names and the party card text. The Playwright
  case checks that a fresh context has no prior Auth0 ID cache.
- Both tasks rejected the same deliberately wrong list, which added the active
  player. Both reports showed the expected and actual names. Playwright's stack
  identified the shared Kotlin assertion. Its trace showed the retired page,
  DOM snapshots, screenshots, browser console, and network events. The WDIO
  HTML and XML reports had the assertion message, and Coupling's completed
  BiDi diagnostic bundle included browser events, page state, and a screenshot.
- Playwright's string overload for page evaluation did not call the supplied
  browser function, which initially left the app signed out. The function
  overload executed the shared Auth0 cache seed. The pilot still compiles the
  existing browser support directory and its WDIO bindings along with the
  Playwright adapter. These dependencies need a separate review before removal.
  A one-off Kotlin/JS incremental linker failure after introducing the new
  classpath cleared after rerunning the executable link task.
- The authenticated trace contained both the cache-seeding token arguments
  and a bearer authorization header. The pilot disables trace retention for
  its authenticated cases. The unauthenticated smoke retains traces, and the
  temporary authenticated probe archives were removed after inspection.

| Headless browser sample | Browser fixture setup, including login | SDK setup | Navigate and read |
| --- | ---: | ---: | ---: |
| Playwright Chromium, first case | 2.30 s | 0.67 s | 0.27 s |
| Playwright Chromium, second case | 1.56 s | 0.32 s | 0.25 s |
| WDIO Chrome, first case | 1.97 s | 0.62 s | 0.15 s |
| WDIO Chrome, second case | 1.38 s | 0.31 s | 0.12 s |

Both used the same local Express instance and Auth0 account, with separate
disposable parties. The Playwright sample used bundled Chromium and traced
both cases. WDIO starts Chrome before the test timing and uses in-app
navigation after login, while Playwright loads the retired route directly.
The second case also has fewer SDK commands. These are smoke measurements and
provide no suite-wide performance or reliability conclusion.

## Closeout Review

- **Question → evidence source.** The [E2E build](../../e2e/build.gradle.kts)
  adds the published runner as an explicit entry point and removes its
  automatic dependency from ordinary `check`. The ordinary run keeps all
  existing WDIO coverage. The
  [HTTPS smoke](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightPilotSmokeTest.kt)
  measures whether the candidate can use the existing Express and Caddy
  stack and whether its failure report identifies an HTTP mismatch.
- **Measurement.** The
  [shared retired-player test](../../e2e/src/retiredPlayersPilot/kotlin/com/zegreatrob/coupling/e2e/test/RetiredPlayersPilotTest.kt)
  uses the existing SDK and disposable-party fixture. Its
  [WDIO](../../e2e/src/wdioPilot/kotlin/com/zegreatrob/coupling/e2e/test/WdioRetiredPlayersPilot.kt)
  and
  [Playwright](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightRetiredPlayersPilot.kt)
  adapters each return the same observed party title and ordered cards. The
  empty case checks missing cards. The deliberate failure checks that an
  active name cannot satisfy the shared assertion. The Playwright adapter
  checks for an empty Auth0 ID cache in every new context.
- **Finding → decision.** The probe showed why traces are worth revisiting.
  The retained authenticated pilot omits them because the raw archive
  captured credentials. The opt-in wiring and shared test remain executable
  for revisiting diagnostic parity without changing the default gate.

The whole-change review covered Testmints phases and assertions, module-local
Gradle wiring and task selection, and browser data handling using Modern Web
Guidance. Application code and browser UI behavior were outside the change.
The review aligned the HTTPS smoke assertion with the repository's Testmints
convention. Candidate CI execution and suite-wide parity remain unverified.
