# Welcome lab baseline

Run directly outside the agent sandbox. On this machine, follow the
[Gradle execution guidance](../../agents.d/context/AGENT_ENVIRONMENT.md#browser-tests-and-sandboxed-daemons).

```sh
./gradlew :e2e:measureWelcomePerformance
```

The task builds and starts the normal local Express stack and uses the existing
WebdriverIO/Chrome tooling. It performs three fresh-profile navigations to
`https://localhost/welcome/`, each followed by a warm refresh. No authentication,
party creation, or saved-data changes are performed. `WDIO_CHROME_BINARY` uses the
same optional installed-browser override as other browser tasks. This opt-in task
always executes and is deliberately outside `check`; timing assertions would be
flaky release gates.

Read `e2e/build/reports/web-performance/welcome.json`. Only `status: complete`
with six samples is a complete run. Preserve this file before the next invocation,
which replaces it; interrupted runs retain `status: partial` and completed samples.
Check the command outcome and timestamp as well as status. Reports contain only
numeric page/resource observations and environment metadata, not URLs, page text,
headers, request bodies, tokens, or party identifiers.

Conditions: 1280x900 outer window, device scale factor 1, no network/CPU throttling.
Actual viewport is recorded per sample. Readiness is the visible “Come on in!”
button; host elapsed time includes WebDriver round trips/polling, while readyAtMs
is the page clock at that observation. Observers initialize before page scripts;
the capture window ends two seconds after readiness. Each session and driver is
closed even on failure. No performance report is cached or reused by Gradle.

Interpretation:

- LCP and CLS are bounded navigation observations, not final page-lifetime or
  field Web Vitals. No INP or interaction trace is measured yet.
- CLS is the largest session-window sum (gaps under 1s, window under 5s), excluding
  shifts following recent input. Unsupported observer metrics remain null; an
  empty supported CLS observation is zero. Missing LCP remains null.
- Long tasks report observed count and total duration. Truncation is disclosed
  if either bounded observer storage or the resource-timing buffer fills.
- Resource count/transfer bytes cover Resource Timing entries only, not the
  navigation document. Cross-origin entries without Timing-Allow-Origin often
  hide their sizes. zeroSizeResourceCount includes unavailable sizes and genuinely
  empty resources; reportedTransferBytes is never a total page-weight estimate.
- Fresh profiles do not reset OS DNS/TLS or remote CDN caches. Welcome content is
  randomized and uncontrolled. Record browser/OS/CPU and source revision/dirty
  state; compare like conditions and retain repeated samples and variation.

Metric aggregation is tested in `:e2e:jsNodeTest` using Testmints. This task
measures signed-out Welcome navigations on an unthrottled connection. CPL-62
records the separate authenticated Party List and Current Pairs calibration.


## Authenticated calibration

- Use the existing Auth0 login and `withDisposableParty` in browser test support.
  Prepare route-specific data inside its callback. The helper assigns a unique
  party ID and cleans up that party. Coordinate with ordinary E2E runs, whose
  bootstrap clears parties visible to the shared test account.
- Seed authentication before measuring. For a cold HTTP-cache sample, clear
  the browser HTTP cache while preserving origin storage. Follow it with a
  normal reload for the warm sample. Record the intervention and any still-warm
  connections or cache layers.
- Record the build revision and configuration, actual viewport, fixture counts,
  animation state, and readiness condition. Keep the browser clock, WebDriver
  elapsed time, and application lifecycle duration distinguishable. Validate
  route and trace queries against the actual Developer settings JSONL export.
- Save each phase as it finishes, including missing metrics and failures. Record
  the runner exit status separately from sample completeness. Check both the
  probe and enclosing harness time limits before combining several phases.

## Browser-protocol network totals (schema 2)

`network` uses WebDriver BiDi events, independent of page Timing-Allow-Origin
restrictions. It aggregates only responses whose requests started in the current
sample; responses from before reset are excluded. It includes the navigation
document, unlike the Resource Timing totals above. Fixed categories are app,
static, modules, fonts, icons, analytics, auth, and other. Hostnames/paths, query
strings, cookies, headers and bodies are discarded; request IDs are held only in
bounded in-memory tracking and never written to reports.

`reportedBytesReceived` is the browser-protocol counter, not a packet capture or
an estimate from decoded body size. Cached responses and missing byte counters
are separate. Pending requests, fetch failures, HTTP errors and dropped tracking
are disclosed. Samples stop after the same bounded observation period, not network
idle. Do not equate protocol totals with complete page-lifetime/wire traffic.
Network event collection adds instrumentation overhead; don't interpret differences
from schema 1 timing as app performance changes. BiDi is required rather than
silently dropping this evidence on classic-only browsers.

The retained schema-2 baseline is
`agents.d/research/WEB_WELCOME_NETWORK_BASELINE.json`. CPL-62 reused the local
Auth0 login and a uniquely named fixture. The ordinary E2E bootstrap clears the
configured test account’s parties.


`abortedRequests` is the subset of failedRequests whose protocol error contains
ERR_ABORTED; only the numeric classification is retained, never error text.
The preliminary network capture in
`agents.d/research/WEB_WELCOME_NETWORK_PRELIMINARY.json` includes 87 unclassified
failed fetches in its first warm sample. The later retained baseline had none in
six samples; that does not establish a cause or fix for the earlier failures.
Keep both observations when assessing variation. Complete means the measurement
sequence finished, not that every sample was free of network errors.


CPL-54 closed as the bounded Welcome baseline/payload-cleanup pass. Its final
clean-commit capture is `agents.d/research/WEB_PERFORMANCE_CLOSEOUT_BASELINE.json`.
[CPL-62](../../agents.d/work_completed/CPL-62-AUTHENTICATED_PERFORMANCE_CALIBRATION.md)
records the authenticated calibration and the decision to keep Joda loading at startup.
[CPL-84](../../agents.d/work_completed/CPL-84-CLIENT_BUNDLE_STARTUP_AND_CACHE_REVIEW.md)
records the completed bundle, startup, and cross-release cache review.
