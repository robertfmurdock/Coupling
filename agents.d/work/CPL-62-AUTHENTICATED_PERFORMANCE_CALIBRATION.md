# CPL-62 — Explain authenticated route performance with application logs

**Work card protocol: 2**

## Goal and Constraints

Calibrate readiness and first-use loading for Party List and saved current pairs.
Bounded route lifecycle summaries must identify when fixture data is available and
the destination action is usable; matched browser observations must show what loads
at startup and when one later route/action first needs a candidate CDN dependency
group. Use that evidence to decide whether one route-only group can safely leave the
startup path, and defer it only if the evidence supports the change. The integrated
outcome is an explanation of authenticated route readiness alongside browser
loading evidence; route observability remains independently useful if no safe CDN
candidate exists. Reuse the signals for support and reliability diagnosis where
their coverage permits. Preserve behavior, visuals, animations, authentication and
ordinary E2E coverage. Do not set timing budgets until variability is understood.

This continues [CPL-54](../work_completed/CPL-54-WEB_PERFORMANCE_MEASUREMENT_FOLLOWUP.md).
Its Welcome lab baseline remains historical evidence, not field certification.
[CPL-52](CPL-52-WEB_CSP_HARDENING_FOLLOWUP.md) owns CSP independently.
[CPL-66](CPL-66-APPLICATION_LOG_PERFORMANCE_OBSERVABILITY.md) owns general runtime
command log quality. Neither card must finish first: reuse existing contracts or
ship a necessary shared change with this card's complete slice and share evidence.
[CPL-84](../work_completed/CPL-84-CLIENT_BUNDLE_STARTUP_AND_CACHE_REVIEW.md)
completed the broader client bundle and cache review and delivered the startup
Kotlin runtime split. This card owns authenticated route readiness and at most
one route-only CDN deferral.

## Feature Flow

```text
Authenticated browser visit to /parties/ or
/:partyId/pairAssignments/current/
  -> client route/data/action lifecycle
  -> PartyListQuery data + “Form a new party!” or CurrentPairsPageQuery
     data + “Prepare to spin!” committed to the DOM (readiness)
  -> bounded summary with route template, outcome and navigation correlation
  -> existing application logging/forwarding path
  -> bounded browser-local history and Developer settings JSONL export

Same authenticated route and release in the existing measurement tooling,
with non-resetting auth/fixture setup as needed
  -> controlled cache state + route/action use
  -> startup and first-use CDN modules / emitted local JavaScript requests
  -> browser request/byte observations aligned with application readiness
  -> matched calibration of startup, readiness and first-use loading
  -> decision on one route-only CDN group; defer only if safe and useful
```

Browser observations complement the
semantic application readiness signal; they do not replace it or establish field
coverage. The card does not provision a log destination, create a new telemetry
transport or require a deployment.

## Evidence Policy and Scope

Start with existing client, SDK and server logs and their actual destinations.
Document what a person with log access can answer before proposing instrumentation.
Route readiness belongs in the application's routing/data/action lifecycle, not
solely in a WebDriver polling loop. Define readiness as fixture data plus the usable
destination action, never just a header/loading shell. Name what that semantic
signal cannot establish about paint, layout or user-perceived responsiveness.

Use bounded structured route/interaction summaries through existing logging paths.
Audit browser-log availability: console output alone does not establish centrally
accessible telemetry. If existing collection cannot carry a required signal, make
that gap and the smallest delivery choice explicit before implementation. Do not
silently add an ingestion service, vendor SDK or browser-to-server transport.
A material infrastructure/scope change must be resolved with the user; keep any
useful local-log slice independently deliverable and central coverage labeled open.

Browser tooling remains appropriate for evidence logs cannot establish: cold/warm
cache control, rendering metrics, protocol bytes, generated imports and first-use
loading behavior. Reuse `e2e/performance/` and ordinary application tests. Do not
create a parallel recorder, observer framework, fixture system or experiment runner.
Apply [tooling purpose and lifetime](../context/GRADLE_PLAYBOOK.md#tooling-purpose-and-lifetime).

## Acceptance Evidence

- Ordinary route logs identify route template, elapsed duration, terminal outcome,
  navigation correlation and available release/environment context. Dynamic party
  IDs, user content, tokens, raw URLs and request bodies are excluded. Define units,
  readiness boundary and sample/collection limitations; missing samples are not zero.
- Supply standard log queries for route count, p50/p95 readiness, failure/cancellation
  rate and correlation with relevant command/request work. Report counts and missing
  coverage; do not sum overlapping child durations as total route time. Include the
  sample count and route/cache/outcome conditions for every summary. The six
  navigations per route are calibration observations, not a stable p95 estimate
  or a timing gate. Show actual emitted records through the available configured
  logging path, not only synthetic fixtures. If the central destination cannot be
  observed without deployment or new access, label that coverage unverified rather
  than making deployment a closure requirement.
- Reproduce `/parties/` and `/:partyId/pairAssignments/current/` with four players,
  two saved pairs and three cold-to-warm pairs (six navigations) per route. Preserve
  the authenticated session and fixture while recording the cache intervention,
  fixture counts, auth/animation state, actual viewport, host/browser and source
  revision.
  Compare application readiness logs to the lab observation and explain differences.
  Retain aborts, failures, null metrics and collection limitations.
  Record `ENABLE_PRERELEASE_FEATURES` as enabled or disabled and relevant
  integration configuration. Match those conditions when comparing samples under
  the [application configuration contract](../context/ARCHITECTURE_CANONICAL.md#build-and-deployment).
  Do not introduce environment-specific measurement or feature configuration.
- For a selected CDN group, retain matched startup/first-use request, byte and full
  emitted-JS comparisons with action/recovery evidence. A runtime inventory that
  rules out a safe candidate can close the loading investigation. The candidate's
  generated imports and consumers must show it is not needed at startup and is
  needed on the measured later route/action; browser evidence must confirm the
  request timing and feature behavior. Logs alone cannot prove actual CDN bytes or
  visual correctness.
- Focused contract tests and `./gradlew check` pass for each implementation slice.
  Existing deployment/log access may validate destination coverage when available;
  this card does not authorize deployment. Explicitly label unverified field coverage.

### Query the browser JSONL export

Keep the export metadata with the analysis. Use a single run's export or select
the matching navigation IDs and client version before grouping. Cache state
comes from the lab sample manifest and is unavailable in an ordinary export.

```sh
jq -s '
  def rate($total): if $total == 0 then null else length / $total end;
  def percentile($p): sort | if length == 0 then null
    else .[((length * $p | ceil) - 1)] end;
  [.[] | select(.type == "client-log-event") | .structuredProperties
    | select(.route_template != null and .route_navigation_id != null)]
  | group_by(.route_template)
  | map(length as $total
    | map(select(.route_outcome == "success") | .route_duration_ms
      | select(type == "number")) as $ready
    | {route: .[0].route_template, count: $total, ready_samples: ($ready | length),
       outcomes: (group_by(.route_outcome) | map({outcome: .[0].route_outcome, count: length})),
       error_rate: (map(select(.route_outcome == "error")) | rate($total)),
       cancellation_rate: (map(select(.route_outcome == "cancelled")) | rate($total)),
       p50_ms: ($ready | percentile(0.50)), p95_ms: ($ready | percentile(0.95))})
' client-logs.jsonl
jq --arg trace 'NAVIGATION_ID' '
  select(.type == "client-log-event" and .structuredProperties.command_trace_id == $trace)
' client-logs.jsonl
```

Durations are monotonic milliseconds from page lifecycle creation to the
terminal outcome. Readiness percentiles use successful records with a numeric
duration. Compare the output with expected navigations to identify missing
coverage. Trace matches show related command work without summing overlapping
durations.

## Safe Slice Sequence

One contributor carries each slice across its required layers through completion.

- [x] Inventory existing route/command signals and log destinations; retain concise
  query examples, missing fields and coverage findings. Choose the smallest useful
  route first. Record the exact semantic readiness/outcome contract and owner in
  the existing client routing/data lifecycle before tests.
- [x] Deliver Party List's structured lifecycle summary. Test successful data plus
  usable action, failed load, superseded navigation/cancellation, repeat navigation
  and duplicate-render protection at the owning boundary. Expect missing, duplicate
  or premature terminal records to fail before edits. Emit once per defined
  navigation outcome; preserve existing behavior and correlate existing commands.
  Test formatter/forwarding preservation in the same slice. Bound log volume and
  exclude sensitive values. This provides useful diagnosis without the lab runner.
- [x] Apply the route record contract to Current Pairs through the existing
  browser-local history.
  Keep the query and lifecycle at `CurrentPairsPage` and report readiness when
  the view commits its existing “Prepare to spin!” link with the query result.
  Include the valid empty state and use saved pairs for calibration. Reuse Party
  List's query trace ID and one terminal outcome per navigation.
- [x] Reuse non-resetting Auth0/fixture setup for matched lab
  calibration. Test preservation of unrelated parties and cleanup limited to the
  owned named fixture. Ordinary E2E bootstrap deletes test-account parties and is
  unsuitable. Preserve configured AWS/SSM credentials and normal login; keep tokens
  in memory. Account for auth asset warming and coexistence with ordinary E2E runs.
- [x] Collect the repeated baseline with existing Gradle measurement capabilities.
  Run the JSONL queries against actual records from both routes.
  Distinguish a browser HTTP-cache intervention from a fresh profile: seed auth
  before measuring, then clear HTTP cache without clearing origin storage.
  Describe any already-warm connections or other cache layers.
  Explain warm refresh, missing LCP and aborts using bounded experiments; preserve
  anomalous samples. No dedicated observer suite or normal timing CI gate. Add an
  interaction trace only for a concrete unanswered question; distinguish lab
  observations from field INP. Treat the planned three cold-to-warm pairs per route
  as descriptive calibration, not reliable percentile or population estimates.
  Field Web Vitals expansion is not required here.
- [ ] Assess and, if safe, deliver one CDN deferral using the sequence below.
  Compare the application route signals alongside necessary browser evidence;
  publish queries and remaining limits for future investigations.

## Route-Scoped CDN Loading

`client/src/jsMain/resources/index.html` eagerly imports every configured CDN
namespace and assigns it to window. Meanwhile, emitted lazy route chunks have
real ESM imports. This suggests possible redundant startup loading of active
chart, clipboard or drag/drop libraries. It does not prove that removing every
namespace assignment is safe: audit globals, side effects, peers, GraphiQL and
first-use behavior first. Preserve inline/server-injected configuration timing.

Use a fresh control from the same revision and build conditions as the candidate.
The historical CPL-54 capture recorded 323 CDN module responses per load. CPL-84
recorded 506 in its later cold Welcome captures, including with the runtime split.
Neither count is an acceptance target.

Screen `@js-joda/core` first. CPL-84's local-bundling variant shifted about
58 KB off Welcome and added about 40 KB at the first TimeZone module import.
That experiment measured a module boundary. The proposed comparison here keeps
the dependency on the CDN and tests deferring its fetch until a consumer needs
it. Start with the saved Current Pairs header, which formats its timestamp
using TimeZone. Confirm the import chain, earliest consumer, global or
side-effect requirements, and actual request timing before selecting the
candidate. If it must stay on the startup path, record why and consider the
next active group.

### Safe Slice Sequence

- [ ] Inventory generated startup/route imports and global/side-effect consumers.
  Choose one active route-only package group. Declare Welcome readiness and the
  affected action/route contract; consult current Modern Web Guidance.
- [ ] Add production-built browser evidence showing that the chosen package is
  absent from startup and loads when actually needed, while the feature works.
  Keep detailed component behavior below E2E. Confirm a meaningful failure before
  changing loading. A source-string test or lower request count alone is insufficient.
- [ ] Defer that group with existing module/route mechanisms. Retain import maps
  and externals where required so code is not simply rebundled locally. Preserve
  singletons and server/dev configuration; obtain approval for any visible changes.
- [ ] Compare all emitted JS including lazy chunks, network bytes and requests,
  cold Welcome readiness, and first usable action on the affected route.
  Compare a direct authenticated route entry and a visit after Welcome where
  applicable to distinguish cold first-use cost from prior module reuse.
  Verify repeat use and error/loading recovery. Use the
  [CPL-84 scorecard](../work_completed/CPL-84-CLIENT_BUNDLE_STARTUP_AND_CACHE_REVIEW.md#experiment-scorecard)
  and retain the matched before/after evidence.

Reuse the generated import map and runtime request inventory from
[CPL-52](CPL-52-WEB_CSP_HARDENING_FOLLOWUP.md) where conditions match. Coordinate
script and header changes there if this work affects their compatibility. CSP
implementation is not a prerequisite for performance investigation, and CDN
deferral is not a prerequisite for CSP. Avoid blanket bundling or self-hosting changes.

## Execution Log

- CPL-54 completed the Welcome-only baseline and unused CDN namespace cleanup.
  Authenticated route readiness, matched authenticated browser calibration and a
  possible active-library deferral remain open here. The existing Welcome sample
  and import/request inventory are context, not evidence of authenticated route
  readiness or safe first-use deferral.
- Inventory completed: the browser client routes actions through
  `LoggingActionPipe` and `ActionLoggingSyntax`, with trace IDs, invocation IDs,
  numeric terminal duration and success/error/cancellation outcomes. The client
  captures an allowlisted subset in origin-local `localStorage` and exposes it as
  user-triggered JSONL from Developer settings. There is no browser-to-central
  forwarding path; console output and local exports do not establish central
  collection. The server's CloudWatch command path belongs to CPL-66 and does not
  include browser route readiness.
- First route selected: Party List. Its semantic ready outcome is the successful
  `PartyListQuery` response rendered with the usable “Form a new party!” link.
  The owner is the Party List page/data-loader lifecycle; loading shell alone is
  not ready. Failures and cancelled/superseded loads terminate as non-ready
  outcomes. This signal does not establish paint, layout stability or perceived
  responsiveness.
- Local JSONL query examples for Party List command timings:

  ```sh
  jq -s '[.[] | select(.type == "client-log-event" and .structuredProperties.command_action == "GqlQuery" and .structuredProperties.command_phase == "end" and (.structuredProperties.command_duration_ms | type == "number")) | .structuredProperties.command_duration_ms] | {count:length,p50_ms:(sort | .[length / 2 | floor]),p95_ms:(sort | .[((length * 0.95 | ceil) - 1) | if . < 0 then 0 else . end])}' client-logs.jsonl
  jq 'select(.type == "client-log-event" and .structuredProperties.command_action == "GqlQuery" and .structuredProperties.command_phase == "end" and (.structuredProperties.command_error == true or .structuredProperties.command_cancelled == true))' client-logs.jsonl
  jq 'select(.type == "client-log-event" and .structuredProperties.command_trace_id == "TRACE_ID")' client-logs.jsonl
  ```

  `GqlQuery` is shared by routes, so these command-only queries cannot attribute
  samples to Party List until its route lifecycle summary supplies route context.
  Percentiles over small or selected local samples are descriptive only. Local
  capture is per browser profile/document, best-effort, bounded by age and storage
  capacity, and subject to user clearing/browser eviction; absent records are
  unknown, not zero. Retain client version and export coverage metadata with any
  analysis. Do not claim server or centrally collected route coverage.
- Measurement tooling reuse: `:e2e:measureWelcomePerformance` already supplies
  pre-navigation page observers, BiDi request totals, six partial-result-safe
  samples, and host/browser/revision metadata. Its route and readiness selector
  are Welcome-specific. `TestLogin.login()` obtains the configured E2E account
  token and seeds Auth0 storage, but ordinary `e2eSetup` owns destructive party
  cleanup. Reuse the login/cache-seeding portion only; authenticated calibration
  still needs a named fixture whose setup preserves unrelated parties and whose
  cleanup deletes only the fixture it created. Do not invoke ordinary E2E setup
  from the measurement task.
- Party List lifecycle slice delivered. `/parties/` now emits one bounded
  `route-lifecycle` terminal record after the rendered “Form a new party!” action
  is available, or when its query fails, returns no data, or is cancelled. The
  record has monotonic elapsed duration, a fixed route template, outcome, action
  usability, and navigation ID; that ID is also the `PartyListQuery` command trace.
  Duplicate terminals are suppressed per navigation, and repeat visits receive
  new IDs. Route fields pass through existing typed client-log capture, while
  dynamic/sensitive values are excluded. Tests cover ready action rendering,
  terminal-state rules, error/cancellation propagation, and ActionLogger capture
  into local JSONL. Central client-log collection and the
  second route remain open.
- Party List readiness shipped in `6974eab0d`. The page owns the lifecycle and
  passes a trace ID and callbacks through the existing components. The page and
  section query ownership guidance is documented in `c03ddd455`. Current Pairs
  instrumentation is next, followed by fixture setup and matched browser runs.
- Current Pairs owns the query and navigation trace. Its existing pairs view
  signals when the data and “Prepare to spin!” link have committed. Missing
  party data ends the route with an error. Leaving before readiness ends it with
  cancellation, including when the query has completed and the view is still
  waiting for authentication. Ordinary E2E browser diagnostics contained a
  successful action-usable record and matching query-end trace for each route
  template. The browser-local JSONL format is shared with Party List. Matched
  authenticated runs still need to verify export coverage and measure both routes.
- The [authenticated calibration](../research/WEB_AUTHENTICATED_ROUTE_CALIBRATION.json)
  used the existing local login, SDK commands, page observers, and browser
  network totals. The temporary probe verified that setup added only its unique
  fixture and that cleanup restored the same 42 unrelated party IDs in both runs.
  The normal Developer settings export contained all 12 control route records
  with matching query-end traces. Query the exported route template and
  navigation ID fields; the console event name is outside the export allowlist.
  The application clock starts at page lifecycle creation. Browser readiness
  includes document startup, lazy loading, and WebDriver observation delay.
  One preliminary warm Current Pairs sample had no LCP entry despite observer
  support, a visible document, a successful readiness record, and no aborted
  requests. The matched repeat reported LCP in all six Current Pairs samples.
  These observations establish neither a cause for the missing entry nor a fix.
