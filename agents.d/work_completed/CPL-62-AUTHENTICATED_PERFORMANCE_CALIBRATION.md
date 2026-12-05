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

This continues [CPL-54](CPL-54-WEB_PERFORMANCE_MEASUREMENT_FOLLOWUP.md).
Its Welcome lab baseline remains historical evidence, not field certification.
[CPL-52](../work/CPL-52-WEB_CSP_HARDENING_FOLLOWUP.md) owns CSP independently.
[CPL-66](../work/CPL-66-APPLICATION_LOG_PERFORMANCE_OBSERVABILITY.md) owns general runtime
command log quality. Neither card must finish first: reuse existing contracts or
ship a necessary shared change with this card's complete slice and share evidence.
[CPL-84](CPL-84-CLIENT_BUNDLE_STARTUP_AND_CACHE_REVIEW.md)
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
  -> existing ActionLogger capture path
  -> bounded browser-local history and Developer settings JSONL export

Same authenticated route and release in the existing measurement tooling,
with non-resetting auth/fixture setup as needed
  -> controlled cache state + route/action use
  -> startup and first-use CDN modules / emitted local JavaScript requests
  -> browser request/byte observations aligned with application readiness
  -> matched calibration of startup, readiness and first-use loading
  -> decision on one route-only CDN group; defer only if safe and useful
```

Browser observations complement semantic readiness with lab measurements of
paint and request timing. The evidence covers the configured local stack.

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

## Outcome

Party List and Current Pairs emit bounded route records in the browser’s local
JSONL export. The authenticated control recorded six navigations per route, each
with a matching query-end trace. The same fixture worked in cold and warm runs.
The sample records show outcomes and timing variation. Central client log
coverage and field performance remain unverified.

The browser readiness values below use the document’s clock. The application
recorded duration from route lifecycle creation. In the control,
the Party List application duration was 254–276 ms across its six samples, and
browser readiness was 497–703 ms. Current Pairs recorded 44–77 ms in the
application and 288–521 ms in the browser. These ranges combine the labeled
cold and warm observations. The
[retained samples](../research/WEB_AUTHENTICATED_ROUTE_CALIBRATION.json)
give the per-navigation values, cache conditions and null metrics.

### Route-Scoped CDN Loading

The emitted Current Pairs route reached `@js-joda/core` through `TimeZone`.
The startup, Welcome, Party List and GraphiQL static import graphs had no Joda
consumer after omitting the eager namespace import. The browser confirmed that
the package remained on the CDN and moved to the first route that needed it.
Auth, routing, motion and rendering packages also appeared in the startup graph.
Charts were outside the measured routes. Clipboard, drag/drop and websocket
dependencies were static Current Pairs imports and would need their own first-use
evaluation.

| Flow | Existing loading | Deferred Joda |
| --- | --- | --- |
| Cold Welcome, module responses | 506 per run | 504 per run |
| Cold Welcome, Joda transfer | About 58.4 kB per run | 0 |
| First Current Pairs visit after Welcome, Joda transfer | 0 | About 58.4 kB per run |
| Welcome readiness, initial and repeat samples | 389–512 ms | 455–3,279 ms |
| Current Pairs first-use readiness after Welcome, initial and repeat samples | 103–140 ms | 144–342 ms |
| Total emitted JavaScript across 114 files | 2,326,649 raw bytes, 693,301 gzip bytes | 2,326,597 raw bytes, 693,311 gzip bytes |

Direct cold entry still fetched both Joda resources. The candidate rendered the
saved timestamp and both pairs, the prepare link opened its route, and returning
to Current Pairs worked. The deliberate network-block attempt produced no
observed blocked request, so failure recovery for the candidate is unverified.
The first candidate run hit the reused browser task’s time limit after writing
its measurements. The shorter repeat completed, with fixture cleanup verified in
both runs.

Keep the existing eager Joda import. Deferral transferred the same bytes on
first use, added latency there in both runs and demonstrated no Welcome timing
gain. These are lab observations over live CDN connections. No timing budget
or population percentile follows from the sample counts. The experiment used
existing route modules and the current browser performance guidance, without
adding a delivery mechanism.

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
- Shared GraphQL command records lacked route context on their own. The route
  navigation ID links them to each route summary. Local capture is best-effort,
  with age and capacity bounds and possible browser eviction. Keep export
  metadata when analyzing coverage.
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
- The restored-control probe produced one Current Pairs error for a missing
  party and one cancellation after leaving during a delayed query. Releasing
  the delayed request produced no additional terminal record. The CDN candidate
  and temporary fixture/measurement changes were removed after collecting the
  evidence. The production delivery configuration stayed with the control.
