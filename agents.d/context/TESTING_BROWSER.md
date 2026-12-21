# Browser and UI Testing

Read with [Testing](TESTING.md) when a change touches rendered UI, client
interaction or accessibility, browser or E2E suites, or browser performance, or
when a browser test fails to start, or when a change is visible. Testing owns the general test-first and
boundary rules; this document owns choosing the UI suite, what browser evidence
establishes, and browser harness diagnostics.

## Choose the UI Suite Before Writing the Test

In the delivery shot, name the owner, required runtime capabilities, and existing
suite. Read tests beside the owner before choosing an application/browser suite.
Accessibility or React Router involvement alone does not require Chrome or E2E.

- Start component-owned rendering and interaction contracts in
  `client/components/src/jsTest` (`:client:components:jsTest`, Node with jsdom).
  Accessible names/descriptions, labels, selected values, dispatched actions, and
  memory-router navigation can be observed here without running the application
  or services. Reuse its router/provider setup; keep application-owned contracts
  with their owner rather than moving production code merely to fit this suite.
- Reserve real-browser tests (`:client:jsBrowserTest`) for assertions that need
  browser behavior jsdom cannot faithfully provide: geometry/reflow, computed
  visual styles, native dialog modality, or inert/focus enforcement. Identify
  that dependency explicitly; a DOM query or simulated user-event Tab sequence
  alone is not a reason to require a real browser. When a browser scenario also
  covers behavior jsdom can observe, test that behavior in
  `:client:components:jsTest` and keep only the browser-dependent assertions in
  the client suite. If a `client/components` component has tests only in the
  client suite and only client code uses it, consider moving it into `client`
  beside its tests. Conversely, if a `client` component is assembled from
  `client/components` parts and its jsdom-observable contracts are held in the
  browser suite only because of where it lives, move it into
  `client/components` and test those contracts there.
- Use E2E for assembled route/auth/service contracts, such as saving a selection
  and loading it again. Keep rendering and input variations at the component
  level instead of repeating full authenticated flows for each variation.

## Browser Interaction Evidence

For navigation/accessibility changes, inspect the rendered interactive structure
as well as the accessible name and destination. Native links and buttons already
participate in Tab order; changing `tabindex` alone does not remove a nested control
or prove there is one focus stop per action. Exercise the claimed focus or keyboard
regression at the owning component/router boundary.

Distinguish simulated user-event keyboard tests, native browser key input, and
calibrated screen-reader checks when reporting evidence. Running a component test
in a browser does not turn simulated Tab into native keyboard evidence. Likewise,
mocked media preferences prove application response to the preference contract,
not OS setting integration. Confirm visible rendering as well as final content
when bypassing animation; omitted animation events must not strand controls.

Direct testing with VoiceOver or another named screen reader is best effort.
For ordinary accessibility acceptance, verify that the rendered UI follows the
applicable HTML and ARIA specifications, and use browser evidence for the
behavior the change claims. For example, inspect exposed names, roles, and
relationships, and exercise native keyboard interaction when it matters.
A direct screen-reader check is a completion gate when the request explicitly
requires it or the change addresses behavior specific to that screen reader.
Record any direct checks actually performed and label spoken output unverified
when it was not observed.

Treat missing browser APIs/providers, module-export mismatches, asset placeholders,
and fixture property shadowing as harness problems until the intended assertion
fails on the product behavior. Reuse real providers and image registries where
needed; placeholder image URLs do not establish successful loading or layout
stability. Keep test-only API fixtures in the harness, with the used event/state
contract, rather than weakening production behavior to accommodate their omissions.

### Browser Performance Evidence

Keep metric aggregation/privacy contracts in Node tests and platform delivery in
browser measurements. Label lab observations separately from field Web Vitals;
missing LCP is not zero, and cross-origin Resource Timing sizes may be hidden by
Timing-Allow-Origin. Report pending, unknown, truncated and failed/aborted samples
explicitly and retain anomalous runs. A completed measurement sequence need not
be error-free. Establish fixture, cache/content conditions and repeated-run
variation before proposing timing budgets or making before/after speed claims.

For each run, record how you know the intended workload occurred. For example,
when timing a populated statistics page, confirm the expected series rendered
during the measurement. A fast empty state answers a different question.
If a defect distorted the workload, follow the
[comparison guidance](TESTING.md#interpreting-test-results).

### Exercise the Production Composition

For trigger, focus and navigation regressions, render the actual owning
composition. A popup exercised through a test-created button proves the popup's
contract, but not that its production trigger is keyboard accessible. Likewise,
a shared card's link test does not prove its use as an unsaved form preview is
safe. Include the relevant new/saved state and inspect ancestors and descendants
for unintended interactive targets; a leaf's tabindex alone is insufficient.
Keep detailed child behavior in child tests and add only the composition evidence
needed to catch the real failure.

For geometry/reflow tests, establish a named, test-owned viewport/container and
assert against that boundary. Avoid locating it through a chain of production
parents. Check the region that must remain reachable, including inner scroll
content when appropriate: a bounded outer shell can conceal overflow inside it.
Use content representative of the reported failure rather than asserting exact
pixel details that are incidental to the intended layout.

## Shared E2E Tests and the Playwright Pilot

Each application E2E scenario has one body in `e2e/src/sharedE2eTest`. Both
runners compile that source and provide adapters for the page operations.

- WDIO adapters live in `src/jsE2eTest` and enter through
  `withSignedInE2eTest`. That provides the per-test lifecycle, identity and
  browser log policy that `e2eSetup` gives other WDIO tests. It reuses one
  signed-in browser, returns to the party list after each scenario, and
  signs in again after the anonymous flow clears storage. Without the lifecycle,
  `validateTestJsonl` rejects unattributed command logs.
- The welcome flow uses `withUnauthenticatedE2eBrowser`: WDIO clears local
  storage under the same lifecycle, and Playwright uses a separate fresh
  context. Both retain the ordinary browser diagnostics.
- Playwright adapters live in `src/jsPlaywrightTest` and enter through
  `withAuthenticatedPage`. It signs in once per run and gives every test
  the same page. Browser state therefore carries over between tests; the
  state that matters lives on the server and is scoped by disposable parties.
  Each test gets the same warning and error policy and a sanitized trace on
  failure. Afterwards the adapter removes the test's listeners and sends the
  page to `about:blank`. An adapter that changes page settings, such as the
  viewport, restores them.
- Moving a test into the shared form deletes its WDIO original in the same
  commit, so each behavior has exactly one copy. Playwright runs the shared
  scenarios in ordinary `check` locally and in CI.
- Use Testmints templates so each shared test shows its starting world, the
  action and one structural assertion. Give fixtures readable names and IDs.
- Runner adapters implement the generic primitives in `E2eBrowser`
  (lookups by role, click, fill, select, navigation and `evaluate`), not
  page-specific actions. Extend it when a batch needs a new primitive. Show
  interactions plainly in the test, as in `browser.button("Save").click()`,
  following [Testing](TESTING.md#test-design-is-different-from-production-design).
  Define any named step in the shared test file, not in an adapter. Prefer
  visible text, roles and names, labels, and control values for observations.
  Keep test logic simple and use runner waits for readiness. Use a shared DOM
  snapshot when a concrete need, such as a structured bulk read or geometry,
  makes user-facing queries unsuitable; consider the cost of many browser calls.
  `navigateBy` accepts and returns every
  dialog, so a missing or unexpected dialog shows up in the assertion.
- Adapters state their waits explicitly. After a bounded wait for a change,
  return the current view even if nothing changed, so the shared assertion
  reports the difference. `waitForText` requires exact visible text; its lookup
  and visibility waits use ten-second bounds. Playwright locators require a single match; WDIO's Testing
  Library lookup also rejects ambiguous text. Scope or distinguish observations
  so unrelated or hidden matches cannot satisfy them. Keep fixture text distinct
  from the page text an adapter waits for.
  A select's `isVisible` is an immediate observation, not a readiness wait;
  establish that the relevant page state has loaded before asserting absence.
  WDIO uses Testing Library's accessible-role query, while Playwright also
  requires a nonempty rendered box. A zero-size accessible select can therefore
  be reported present by WDIO and not visible by Playwright.
  Snapshot checks using client rectangles and CSS `visibility` detect common
  hidden states but do not establish opacity, occlusion, or viewport exposure.
- Run the Playwright suite directly with `./gradlew :e2e:playwrightRun`.
  Use `./gradlew :e2e:e2eRun` to run the shared scenarios through WDIO and
  exercise the real WebDriver diagnostics fixture. Playwright retains traces
  in `e2e/build/reports/playwright/traces/`, with credential headers, cookies
  and known tokens removed. In CI, `collectResults` copies the traces to
  `e2e/results/playwright/traces/` inside the 10-day `test-output` artifact.
- For a focused Playwright scenario, run
  `./gradlew :e2e:jsNodePlaywrightTest --tests '*scenarioName*'` and confirm
  its XML report contains the intended test. The `playwrightRun` lifecycle task
  does not accept `--tests`, and a filter that matches nothing can pass.

## Browser Diagnostics

The E2E runner installs browser capture before navigation. BiDi sessions collect
console/script events and failed-network/HTTP-error metadata; classic sessions
use browser-console polling. Browser WARN/ERROR entries fail bootstrap or the
associated application test, including errors reported by structured loggers.
There are no warning exemptions or blanket log purges. Genuine cancellation is
re-thrown and logged as cancellation, not an application error.

WDIO's BiDi capture does not report browser-generated network errors, such as
a failed WebSocket handshake, so the policy cannot fail on them. Playwright's
console events include them.

Failed WDIO tests write bounded, sanitized JSON evidence and best-effort page state
and screenshots under `e2e/build/reports/e2e/browser-diagnostics/`. Existing result
collection places these under
`build/test-output/e2e/results/e2e/browser-diagnostics/` for CI upload. An incomplete
bundle means the diagnostic deadline interrupted collection; counters disclose
truncated/dropped entries. Diagnostic failures must not replace the primary test
failure. Passing application tests do not take diagnostic snapshots/screenshots.

Harness verification tasks are `:e2e:browserDiagnosticsTest` (15 Kotlin/JS Node tests)
and `:e2e:browserDiagnosticsBrowserTest` (two real-Chrome Kotlin/JS tests). Both use
TestMints setup/exercise/verify/teardown and standard Gradle XML/HTML test reports.
`src/jsTest` and `src/jsDiagnosticsBrowserTest` are separate source sets and
compilations; no class/file-name filters select the browser tests. Shared test
bindings and fixtures live in `src/diagnosticsTestSupport`. The fast task never
launches a browser. The browser fixture deliberately
injects failures and writes its expected evidence under
`e2e/build/reports/browser-diagnostics-fixture/`, even when its assertions pass.
Run browser-bearing tasks outside the sandbox with a daemon started outside it,
following the [agent execution environment](AGENT_ENVIRONMENT.md#browser-tests-and-sandboxed-daemons). Capture ownership, limits, and redaction live in
`e2e/diagnostics/browser-diagnostics.mjs`.

The fixture owns ChromeDriver before requesting a session and stops it even when
session creation fails; the original startup error remains the test failure.

Use Gradle's `--tests` option for focused E2E scenarios, matching the TestMints
test method name, for example
`./gradlew :e2e:e2eRun --tests 'canSaveEditsCorrectly'`. The E2E runner maps this
filter to Mocha's substring filter; class-qualified Gradle patterns can select no
TestMints scenarios because the runner's displayed test title is the method name.
Confirm the focused report contains the intended scenario, then omit the filter
for the full-suite gate.

### Chrome for Testing startup failures

If `:e2e:jsNodeDiagnosticsBrowserTest` or `:e2e:e2eRun` reports `tab crashed` or
`session not created` on `POST /session`, first confirm Gradle ran outside the
agent sandbox and used a daemon started outside it, following the [agent execution environment](AGENT_ENVIRONMENT.md#browser-tests-and-sandboxed-daemons).
On macOS, look for matching
`Google Chrome for Testing*.ips` reports in `~/Library/Logs/DiagnosticReports/`.
The WebDriver error or test output gives the browser version. For the diagnostic
fixture, the XML report is under `e2e/build/test-results/jsNodeDiagnosticsBrowserTest/`.
A crash during session creation can happen even when the cached executable
prints its version.

After the tests stop, list the WebdriverIO browser cache and move aside just
the Chrome for Testing directory for the platform and version that crashed.
Run this from a POSIX shell and replace the example directory name with the
one from your cache.

```sh
cache_root="${WEBDRIVER_CACHE_DIR:-${TMPDIR:-/tmp}}"
ls "$cache_root/chrome"
entry="$cache_root/chrome/mac_arm-157.0.8103.38"
backup=$(mktemp -d "$cache_root/chrome-recovery.XXXXXX") &&
  mv "$entry" "$backup/" &&
  printf 'Saved the old download in %s\n' "$backup"
```

With `WDIO_CHROME_BINARY` unset, force the browser test task to run so
WebdriverIO downloads Chrome again. This task starts its own local fixture
and can check browser startup without bringing up the application stack.

```sh
fish -lc 'env -u WDIO_CHROME_BINARY ./gradlew :e2e:jsNodeDiagnosticsBrowserTest --rerun'
```

Once the focused check passes, retry the original build command.

If the fresh download still crashes, compare with installed Chrome. Both
browser runners honor `WDIO_CHROME_BINARY`.

```sh
fish -lc 'env WDIO_CHROME_BINARY="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" ./gradlew :e2e:jsNodeDiagnosticsBrowserTest --rerun'
```

## Record Visual Evidence

Capture affected states before visual edits. For a confirmed visual change, open
one GitHub issue with the card ID and card link, then link it under **Visual
evidence** on the card. Reuse that issue for every visual slice. No visible change
means no evidence issue or screenshot pair is required.

Use `gh` to create, update, and close issues. Upload labeled captures with the
CLI’s attachment support, for example:

```sh
gh issue comment <issue-number> --body 'Implementation: <commit-sha>' \
  --attach './before.png#Before — desktop' \
  --attach './after.png#After — desktop'
```

Record the source revision in the evidence issue when it identifies what was
captured. Record actual image and viewport dimensions. A requested window size
does not prove the viewport size. Match viewport, theme, and sample data
where practical; disclose differences. Add clips when motion or timing matters.
Verify uploaded attachments before closing the issue. Use the opt-in
[`captureVisualEvidence` task](../../e2e/visual-evidence/README.md) for named local
fixtures, labeled PNGs and manifests with measured viewport/image dimensions.
