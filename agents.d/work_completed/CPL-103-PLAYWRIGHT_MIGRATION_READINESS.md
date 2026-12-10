# CPL-103 — Verify Playwright diagnostics and migration readiness

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-09; low confidence):** 3 days. Covers a
credential-safe trace, CI and failure-policy checks, and a small side-by-side
batch. The estimate assumes the current JSMints release provides enough
control over capture and reporting. An upstream change or a missing touch
binding could extend the work.

**Started:** 2026-12-10, about 7:00 a.m. EST.
**Completed:** 2026-12-10, about 12:00 p.m. EST, based on local integration
onto `master`. The push awaits maintainer authorization.

**Elapsed:** About five hours in one session.

**Focused:** About four to four and a half hours. That excludes roughly 40
minutes of unattended CI runs on the experiment branch.

Actuals came in well under the three-day estimate. The CPL-88 pilot already
provided shared registration, the Auth0 fixture and the HTTPS setup. JSMints'
new tracing API was blocked by the Kotlin pin, but the native recording that
replaced it was small. Scope also grew during the card: the local WebSocket
routing fix, the JSONL lifecycle fix and the first adoption batch.

## Goal

Decide whether Playwright is ready for incremental adoption in Coupling E2E.
[CPL-88](../work_completed/CPL-88-JSMINTS_PLAYWRIGHT_ASSESSMENT.md) proved that
both runners can discover shared Kotlin/Testmints cases and fail the same
assertion. Its Playwright trace also captured Auth0 tokens in the setup
arguments and network headers. Start from the opt-in pilot on `master` and
keep WDIO as the default until the maintainer approves an adoption slice.
The [JSMints runtime controls issue](https://github.com/robertfmurdock/jsmints/issues/1408)
tracks fixture-level tracing controls for the first slice.

## Feature Flow

- A contributor runs `./gradlew :e2e:playwrightRun`. Each shared E2E test in
  `src/sharedE2eTest` runs through the Playwright adapter in a fresh signed-in
  context. The same tests also run through the WDIO adapter in ordinary
  `check`.
- When a Playwright case fails on an assertion, a browser warning or error, or
  a browser launch, Gradle reports the primary failure. A failure after the
  page opens keeps a sanitized trace under
  `e2e/build/reports/playwright/traces/`. Collected CI output keeps the
  archive for 10 days.
- Playwright stays out of `check` and the `master` build until cutover. A
  draft PR verified its CI step and failure reporting.

## Slices and acceptance evidence

1. **Make authenticated traces safe to share.** Done; see the Execution Log.
   Use the existing authenticated
   retired-player case to compare the candidate artifact with the sanitized
   WDIO bundle. Exercise a deliberate failure with synthetic credential
   sentinels in evaluated arguments, request headers, cookies, URLs, and
   bodies where applicable. Verify that the shareable archive excludes them
   while retaining enough page state, console output, and network information
   to diagnose the failure. Test the artifact path for a capture or
   sanitization failure so CI cannot upload the raw archive. If the published
   JSMints API cannot meet this contract, record the smallest upstream change
   needed and leave authenticated trace retention disabled.
2. **Prove failure and reporting parity.** Done; see the Execution Log.
   Run the pilot through CI with
   explicit browser provisioning. Observe a deliberate assertion failure, a
   browser warning or error that would fail WDIO, and a browser launch failure
   before a page exists. Verify the primary failure remains actionable when
   capture fails. Confirm which artifacts and test results reach Gradle, the
   dashboard, and CI uploads. Check that ordinary `check` still schedules
   WDIO without launching or provisioning a Playwright browser.
3. **Run a small mapped migration batch.** Done; see the Execution Log.
   Use the shared retired-player case
   as a control and assess the two active touch drag/drop cases. Record the
   discovered case names, fixtures, assertions, and required browser input.
   Verify equivalent touch input and resulting player or pin changes on both
   runners. Introduce the same reversible behavior fault where browser
   semantics could weaken the evidence. Keep WDIO coverage for any case that
   lacks a passing equivalent.

## Outcome

All three gates were met, and Playwright is ready for incremental adoption
through shared registration.
- Authenticated failure traces are safe to share.
- Assertion, browser warning and launch failures report correctly in CI.
- Touch drag/drop gives equivalent evidence on both runners.

The pilot cases became the first shared batch and replaced their WDIO
originals. The adoption rules live in
[Browser and UI testing](../context/TESTING_BROWSER.md#shared-e2e-tests-and-the-playwright-pilot).

Remaining scope and follow-ups:
- Move the remaining 56 WDIO browser scenarios in page-sized batches. The first
  ordinary page should test the approach against its adapter-growth, explicit
  wait and readability checks.
- Bring the CI step from the experiment PR back once `check` runs both suites
  or cutover begins.
- WDIO's collector misses browser-generated network errors. Its warning
  policy needs its own follow-up.
- Switch the native tracing calls to JSMints 6.17's typed API when Kotlin is
  unpinned.
- A reused configuration cache reuses `testRunIdentifier`, so one run's
  JSONL lines can merge into the next.
- Visual evidence capture and welcome performance measurement remain
  separate WebDriver consumers.

## Execution Log

- JSMints 6.17.0 lets a fixture delay tracing and control it through
  `page.context`. Passing `startTracingAutomatically = false` lets the
  fixture start a recording after Auth0 cache seeding, and failure retention
  still covers it. A failed export is attached to the original failure and
  the context still closes. Authenticated requests made during the recording
  can still carry credentials, so slice 1 still needs a sanitized artifact.
  [Upstream change](https://github.com/robertfmurdock/jsmints/commit/a4ec823ff) ·
  [Runtime controls issue](https://github.com/robertfmurdock/jsmints/issues/1408)
- Coupling cannot use that API yet. JSMints 6.14.42 and later require
  Kotlin 2.5, and Coupling keeps Kotlin at 2.4.21 while
  [KT-92360](https://youtrack.jetbrains.com/issue/KT-92360) remains open.
  Upgrading also turns Apollo's `@Serializable(with)` warnings into errors in
  `:client`. The maintainer chose to keep JSMints 6.14.41 and control the
  recording through the native Playwright context. Switch to the typed
  `page.context` tracing once Kotlin is unpinned.
- Slice 1 landed. The authenticated pilot disables JSMints tracing and starts
  a native recording after Auth0 seeding and the Party List check. On failure,
  `withShareableTrace` stops the recording into a temporary staging directory.
  It redacts credential headers and cookie values in the network log and
  replaces the known tokens in every entry. Only the sanitized archive is
  written to JSMints' trace directory, and the staging directory is always
  deleted. A retention failure is attached to the test failure, and no
  archive is left behind.
  [Shareable trace](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/ShareableTrace.kt) ·
  [Sentinel and failure tests](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/ShareableTraceTest.kt)
- Evidence from real browser runs. The sentinel test puts a known value in an
  evaluated argument, a URL and a request body, and puts unknown values in an
  extra authorization header and a cookie. The retained archive contains none
  of them. It keeps the console marker, both network requests and DOM
  snapshots. Disabling header redaction made only the header and cookie
  sentinels fail. In a deliberate authenticated retired-player failure, the
  trace omitted the cache-seeding call and every JWT-shaped value. The
  GraphQL request's authorization header was redacted. The archive kept the
  retired page snapshots, screencast frames, browser console and network
  statuses. The Gradle result names the trace path. Compared with the WDIO
  bundle's sanitized event list, page state and one screenshot, the trace adds
  actions, DOM snapshots over time and complete network metadata. The
  assertion message remains only in the Gradle result. CI upload of the trace
  directory belongs to slice 2.
- The maintainer set artifact retention by content. CI keeps the
  `test-output` bundle for 10 days because it holds full recordings,
  screenshots and page state. This applies to the existing WDIO diagnostics
  and to any Playwright traces added in slice 2. The `ci-evidence` dashboard
  summary keeps its 90 days, the repository's GitHub maximum. Keeping
  summaries longer would need storage outside Actions artifacts and is not
  part of this card. Playwright built a trace `secrets` option for 1.65 but
  reverted it before release, and closed the request as out of scope on
  December 7. Its guidance is to treat traces as sensitive and restrict
  access, so Coupling uses both sanitization and short retention.
  [Upstream request](https://github.com/microsoft/playwright/issues/38673) ·
  [Playwright secrets guidance](https://playwright.dev/docs/ci-intro#properly-handling-secrets)
- Slice 2 starts with the browser warning policy. The authenticated
  Playwright pilot checks the WDIO rule after login and again after each
  test. `BrowserLogPolicy` sends console and uncaught page error events
  through WDIO's `normalizeLog`, so both runners classify and sanitize
  entries the same way. A test's own failure remains primary. A failure
  caused only by the policy happens inside the recording and retains a
  sanitized trace. The real retired-player flow reports no warnings under
  Playwright. A warning injected on the retired page failed the case with
  its message and produced a trace. The remaining slice 2 work is the CI
  step, followed by observing failures on an experiment branch through a
  draft PR. That branch will not be merged; its findings return to
  `master`.
  [Log policy](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/BrowserLogPolicy.kt) ·
  [Policy tests](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/BrowserLogPolicyPlaywrightTest.kt)
- Slice 2 evidence came from a CI step on the experiment branch. The step ran
  `:e2e:playwrightRun -PplaywrightInstallSystemDeps=true` after
  `check release` and before results collection. It took about two minutes,
  most of it installing Chromium and its system dependencies. Ordinary
  `check` in CI still ran WDIO `e2eRun` and no Playwright task. The
  maintainer decided to keep Playwright out of the master build until
  cutover, or until `check` runs both suites together. The step was
  therefore not merged, and the pilot remains a local opt-in run. The
  adoption slice should bring the step back as part of `check` or the
  cutover.
- Failure evidence from the
  [experiment PR](https://github.com/robertfmurdock/Coupling/pull/3519), which
  was closed without merging:
  - Passing run: the dashboard summary counted 1284 tests against master's
    1275, including the nine pilot cases. The Gradle XML for the pilot was
    included in the 10-day `test-output` artifact.
  - Assertion failure: Gradle printed the failed cases. The XML has the
    expected and actual player lists and the trace path. The dashboard
    recorded two failures. The uploaded traces are under
    `e2e/results/playwright/traces/` with the same file names. They contain
    no JWTs, the authorization header is redacted, and each has 14 to 16 DOM
    snapshots. The printed path is the runner's path, so find the artifact
    entry by file name.
  - Browser warning: both authenticated cases failed with
    `Browser reported warnings or errors: ["CI experiment warning"]` and
    uploaded sanitized traces containing the warning.
  - Launch failure: every case failed immediately with Playwright's
    missing-executable error, and the dashboard counted all nine. No traces
    were written. In the sentinel tests, the launch error was reported ahead
    of their own failure. The retention-failure test passed in CI, so a
    failed capture leaves nothing to upload.
- Slice 3 mapping. The touch cases discovered in
  `PrepareToSpinPageE2ETest` are listed below. Both use the `pinPartySetup`
  party with five players and a pin. WDIO starts the polyfill with
  `forceApply` and sends W3C touch pointer actions: down, a 40 px nudge over
  200 ms, a 200 ms pause, a 300 ms move to the first player in the second
  pair, a 200 ms pause, then up. The viewport is at least 1200 px tall.
  - `touchDropSwapsPlayersBetweenPairs`: spins all players, swaps the first
    players of the first two pairs and checks for no "Swap with…" action.
  - `touchDropMovesAnAssignedPinWithoutOpeningItsAction`: uses an SDK pairing
    with the pin on the first pair. It moves the pin and checks for no
    "Move to…" action.

  The shared pilot suite runs both behaviors on both runners. The SDK saves
  four players, a pin and a pairing directly, with no spin. Each case asserts
  the whole view: players and pins per pair, plus the open actions. Playwright
  has no touch drag API, so its adapter sends the same timed sequence through
  Chromium's CDP `Input.dispatchTouchEvent` to the same forced polyfill. Both
  runners read the pairs with one DOM script and the actions with their own
  role queries. Both cases passed on both runners. The original WDIO cases
  stay in `check`.
  [Shared touch suite](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/TouchDragDropE2ETest.kt) ·
  [Playwright touch input](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightTouchDragDrop.kt)
- The same reversible client faults were caught by both runners. Making the
  player drop target report the wrong pair failed both player swap cases,
  including the original WDIO case. Skipping the pin move failed both pin
  cases. Skipping `DraggableThing`'s drop callback changed nothing, because
  the drag source's end callback performs the swap.
- The Playwright log policy found a defect that WDIO missed. The browser
  client connects to `wss://socket.localhost/`, matching the deployed API
  Gateway root path. The local upgrade server accepts only `/api/websocket`,
  so every socket page received a handshake 404 and no live updates. The SDK
  WebSocket tests passed because they request `/api/websocket` directly. WDIO
  stayed green because its BiDi capture never reported the browser-generated
  WebSocket error or the handshake. Its bundle for the same page had no
  socket entry. No test asserts on socket delivery. Caddy now rewrites `/` to
  `/api/websocket` for `socket.localhost`. A probe saw the real page connect
  and receive presence and pair adjustment frames. The opt-in Playwright
  pilot is the only automated check that catches this. The WDIO collector's
  blindness to browser-generated network errors weakens its warning policy
  and needs its own follow-up. The WebSocket URL carries the access token in
  its query string. Traces of these pages showed `token=[redacted]`.
  [Caddy rewrite](../../Caddyfile)
- Decision: adopt Playwright incrementally through shared registration.
  Moving a batch puts each test body in `src/sharedE2eTest` with one adapter
  per runner, and deletes the WDIO originals in the same commit, so each
  behavior has one copy. WDIO runs the shared tests in ordinary `check`, and
  Playwright runs them opt-in until cutover. If Playwright stalls, nothing
  is duplicated: WDIO still covers every test, and the idle Playwright
  adapters can be deleted. The first adoption batch should test the approach
  on one ordinary page. Measure adapter growth against reuse, confirm every
  wait and absence check states its behavior, and check readability before
  making it the default.
- The pilot cases became the first batch.
  - The shared retired-player and touch tests now run under WDIO in `check`.
  - The originals `showsTheRetiredPlayers`,
    `touchDropSwapsPlayersBetweenPairs` and
    `touchDropMovesAnAssignedPinWithoutOpeningItsAction` were removed.
  - `-PcouplingPlaywrightPilot` was removed.
  - WDIO now runs 67 cases (66 − 3 + 4) and Playwright 11.
  - A Testmints review moved both suites onto test templates. Each test now
    shows its starting world, the action and one structural assertion. The
    touch tests use named players and a fixed pin ID instead of indices.
  - Renaming the party to "Retired Players" made Playwright's single-match
    title lookup fail, while WDIO would have passed, so the party is now
    "Retirement Party".
- The shared tests initially skipped `e2eSetup`'s per-test lifecycle, and
  `validateTestJsonl` rejected their unattributed command logs. The CPL-88
  and slice 3 WDIO pilot runs had written the same unattributed logs, which
  left 124 history violations. The lifecycle is now `withE2eTestLifecycle`,
  shared with `e2eSetup`. WDIO adapters enter through `withSignedInE2eTest`.
  The 124 unattributed command lines from those six pilot runs were removed
  from the local `test.jsonl`, and history validation passes. A reused
  configuration cache also reuses `testRunIdentifier`, so `validateTestJsonl`
  can merge a previous run's lines into the current one.
  [Shared E2E lifecycle](../../e2e/src/jsE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/E2eSetup.kt)

## Closeout Review

```
Contributor / check ──▶ shared E2E test (src/sharedE2eTest)
                          │ template: runner adapter → disposable party → Testmints phases
             ┌────────────┴────────────┐
       WDIO adapter                Playwright adapter
  withSignedInE2eTest          withAuthenticatedPage
  (lifecycle, checkLogs)       (Auth0 seed → log policy → shareable trace)
             │                         │
     WDIO session + BiDi        Chromium context + CDP touch
             └────────────┬────────────┘
                 Coupling client ⇄ local Express (+ Caddy socket rewrite)
```

- **Introduced:**
  - [`withShareableTrace`](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/ShareableTrace.kt)
    records after sign-in and writes only a sanitized archive.
  - [`BrowserLogPolicy`](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/BrowserLogPolicy.kt)
    applies WDIO's `normalizeLog` to Playwright console and page errors.
  - [`withAuthenticatedPage`](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightAuthenticatedPage.kt)
    composes sign-in, the log policy and the shareable trace for Playwright
    adapters.
  - [Playwright touch input](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/PlaywrightTouchDragDrop.kt)
    sends CDP touch events.
  - The shared tests and
    [`PairAssignmentsView`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PairAssignmentsView.kt).
- **Extracted:**
  [`withE2eTestLifecycle` and `withSignedInE2eTest`](../../e2e/src/jsE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/E2eSetup.kt)
  came out of `e2eSetup`, so shared tests receive the same per-test identity
  and log policy.
- **Changed in place:**
  - The
    [Caddy socket route](../../Caddyfile) now serves the deployed root path.
  - The `test-output` CI artifact keeps 10-day retention.
  - The `-PcouplingPlaywrightPilot` switch was removed.
  - The three WDIO originals were deleted.

Evidence walkthrough:

- A contributor can share a failing authenticated trace.
  [`failedRecordingRetainsDiagnosticsWithoutCredentials`](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/ShareableTraceTest.kt)
  puts known and unknown credential sentinels into a real recording. It shows
  that none survive, while the console, network requests and DOM snapshots
  do.
  [`failedTraceRetentionKeepsTheOriginalFailureWithoutAnArchive`](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/ShareableTraceTest.kt)
  shows that a failed write leaves nothing behind and keeps the test's own
  failure.
- Playwright applies WDIO's warning rule.
  [`BrowserLogPolicyPlaywrightTest`](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/BrowserLogPolicyPlaywrightTest.kt)
  fails on a console warning, a structured error logged at info level and an
  uncaught page error, and passes informational output.
- One test body proves the behavior on both runners.
  [`RetiredPlayersPageE2ETest`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/RetiredPlayersPageE2ETest.kt)
  checks the retired cards and an empty list.
  [`TouchDragDropE2ETest`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/TouchDragDropE2ETest.kt)
  checks that a touch drag swaps Alex and Jordan, or moves the pin, without
  opening an action menu. The same client faults broke both runners.
- CI reporting evidence is in the
  [experiment PR](https://github.com/robertfmurdock/Coupling/pull/3519). It
  covered the dashboard counts, the 10-day artifact contents, sanitized
  uploaded traces and launch-failure reporting.

The whole-change review covered several areas:
- A Testmints pass moved the shared tests onto templates with named fixtures
  and structural assertions.
- An unused `TouchSwap.pairs`, an unused default touch selector and an unused
  `Page` receiver were removed.
- The Gradle changes, a removed property, source directories and two
  dependencies, were reviewed by hand. A full build audit would not have been
  proportionate.

The WDIO and Playwright adapters still carry similar scripts for finding touch
points. Playwright's version also forces the polyfill, and each is runner-side
input code. A shared script can wait until a later batch needs touch input
again.
