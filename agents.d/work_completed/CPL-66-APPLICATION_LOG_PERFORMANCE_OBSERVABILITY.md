# CPL-66 — Diagnose runtime command performance from ordinary logs

**Work card protocol: 2**

## Goal and Constraints

Use ordinary server logs to investigate command latency, failures,
cancellations, and release differences with standard log queries. Scope the work
to command lifecycle events, their runtime serialization, and correlation with
the existing request path. Preserve action results, exception and cancellation
propagation, and existing log consumers. Use existing destinations and access.

[CPL-5](../work/CPL-5-TEST_SUITE_PERFORMANCE_IMPROVEMENT_TASK.md) owns test runtime
improvements. [CPL-62](CPL-62-AUTHENTICATED_PERFORMANCE_CALIBRATION.md)
completed browser-local route readiness and the CDN assessment.
See the [observability contract](../context/ARCHITECTURE_CANONICAL.md#observability).

## Feature Flow

Follow one Party Configuration load from the browser to an operator query. Its
`PartyQuery` is a read operation, so it can be exercised safely in any stage.

```mermaid
flowchart LR
    SDK["SDK · defaultClient"] -->|X-Request-ID| Tracer["Server · Tracer"]
    Tracer -->|request.traceId| Dispatch["Server · CommandDispatcher"]
    Tracer -->|request.traceId| Req["Server · RequestLogger"]
    Dispatch -->|traceId| Pipe["Action · LoggingActionPipe"]
    Pipe -->|StructuredLogFields| Fmt("Logging · structured JsonFormatter")
    Fmt -->|structuredProperties JSON| Logs["CloudWatch · API Lambda log group"]
    Req -->|traceId text| Logs
    Logs -->|invocation and trace IDs| Query("Ops · documented queries")
```

Rounded boxes were introduced by CPL-66. Square boxes are existing stages that
CPL-66 extended or reused. The action pipe owns command elapsed time. The request
logger has a separate elapsed boundary. A trace may span several invocations,
including repeated or concurrent calls to the same command. Client log capture
and additional infrastructure are outside this card's scope.

### Component map

- **SDK · defaultClient.** Existing
  [`defaultClient`](../../sdk/src/commonMain/kotlin/com/zegreatrob/coupling/sdk/KtorSyntax.kt#L12)
  sends the caller's trace ID as `X-Request-ID` on every request. It was
  reused unchanged.
- **Server · Tracer.** CPL-66 changed
  [`tracer`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/middleware/Tracer.kt#L6)
  in place. It accepts the header only when it parses as a UUID and otherwise
  generates one, so a client cannot inject an arbitrary string into the log
  fields. Both the request logger and dispatch read `request.traceId`.
  [Correlation change](https://github.com/robertfmurdock/Coupling/commit/a4ee4747c).
- **Server · RequestLogger and CommandDispatcher.** Existing
  [`logRequestAsync`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/middleware/RequestLogger.kt#L12)
  writes one text record per request with its trace ID and request duration.
  [`CommandDispatcher`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/CommandDispatcher.kt#L143)
  builds the `LoggingActionPipe` with that trace. Both were reused unchanged.
- **Action · LoggingActionPipe.** CPL-66 extended
  [`ActionLoggingSyntax.logBlock`](../../libraries/action/src/commonMain/kotlin/com/zegreatrob/coupling/action/ActionLoggingSyntax.kt#L19)
  in place. Each execution gets an invocation UUID and a monotonic start mark.
  Success, error, and cancellation each write exactly one terminal with
  `command_outcome` and `command_duration_ms`, then rethrow the original
  failure. The payload is a
  [`StructuredLogFields`](../../libraries/logging/src/commonMain/kotlin/com/zegreatrob/coupling/logging/StructuredLogFields.kt#L3),
  introduced here. It carries the typed command fields and still behaves as the
  legacy map, so existing message text and map consumers are unchanged.
  [Typed fields](https://github.com/robertfmurdock/Coupling/commit/5032c4440) ·
  [Invocation timing](https://github.com/robertfmurdock/Coupling/commit/3e94d1b44).
- **Logging · structured JsonFormatter.** CPL-66 introduced
  [`JsonFormatter.withStructuredFields`](../../libraries/logging/src/jsMain/kotlin/com/zegreatrob/coupling/logging/JsonFormatter.kt#L15).
  It formats `StructuredLogFields` payloads as JSON with an allowlisted
  primitive `structuredProperties` object and delegates other events to the
  fallback formatter. Server
  [`main`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/Main.kt#L28)
  installs it around the existing formatter at startup. Other consumers are
  unaffected:
  [client log capture](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/ClientLogCapture.kt#L76)
  drops the payload before formatting and keeps its own safe-field filter. The
  plain formatter still omits structured payload properties. The client's
  later [`RouteLifecycle`](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/routing/RouteLifecycle.kt#L33)
  reuses `StructuredLogFields` for its own route records.
- **Ops · documented queries.** CPL-66 added
  [Query server command logs](../../Architecture.md#query-server-command-logs).
  It describes the field contract, `jq` queries over local Compose output, and
  Logs Insights extraction plus latency, outcome-rate, coverage, and
  one-request queries for the Lambda text envelope.
  [Query documentation](https://github.com/robertfmurdock/Coupling/commit/28bd8ff37).

## Starting Evidence

The state before CPL-66 changed the emitter and formatter.


- `ActionLoggingSyntax` emits start and end phases with a trace ID. Success
  carries numeric duration in the in-process payload. Exception and cancellation
  terminals omit duration. `LoggingActionPipe` also emits a diagnostic error for
  ordinary failures.
- The server bundle calls `main()` and starts with Kotlin Logging's default
  formatter. The shared `JsonFormatter` omits properties for `ActionLogger`
  and stringifies property values for other loggers.
- `ClientLogCapture`, the Gradle `CommandLogNormalizer`, and E2E `CheckLogs`
  are affected consumer boundaries. Structured fields in test JSONL or client
  capture alone cannot establish the raw runtime JSON or destination shape.

## Event Contract

Keep the existing operation, phase and trace fields. Give each invocation its
own ID, shared by its start and terminal events. For success, thrown errors and
cancellation, emit exactly one terminal record with an explicit outcome and
nonnegative numeric elapsed milliseconds from a monotonic clock. An interrupted
process can leave an unmatched start. Add parent linkage only if a supported
query requires it.

Keep structured command fields bounded and allowlisted, with stable operation
names and no tokens, headers, bodies, user content or dynamic resource IDs.
Preserve the existing message and compatible consumer behavior. Carry service,
environment and release dimensions where existing context supplies them.

## Acceptance Evidence

- Verify terminal timing and outcomes at the action-pipe boundary, including
  failure and cancellation propagation and one terminal per invocation.
  Use a representative local server query to verify numeric duration in
  ordinary runtime output.
- Follow the Party Configuration request from its SDK header to its server
  request and command logs. Verify distinct invocation IDs for separate action
  executions on the same trace. Record unavailable access or collection as an
  open evidence gap.
- Provide copyable `jq` and available destination-native queries for counts,
  p50/p95 by operation and outcome (and release where available), error and
  cancellation rates, unmatched starts, missing durations, and a correlated
  request. State window, denominator and sample size. Compute latency within
  each boundary and keep overlapping child timings out of request totals.
  Report filtering, sampling, retention or volume limits that affect coverage.
- Use normal CI and deployment health evidence for delivery. Verify CloudWatch
  field preservation with the bounded check below. Follow the
  [shared delivery and closeout procedure](../context/WORK_CHECKLIST.md#resume-deliver-and-close).

## Test walkthrough

An operator wants to know how long one command took, how it ended, and which
request caused it. Follow that question from the SDK header to the query result.

1. **SDK · defaultClient.** A dispatched query sends the configured trace as
   `X-Request-Id`. The mock engine captures the header and the assertion fails
   if the SDK sends a different or missing value.
   [`sdkWillSendTraceAsHeader`](../../sdk/src/commonTest/kotlin/com/zegreatrob/coupling/sdk/SdkTest.kt#L23).
2. **Server · Tracer.** A valid SDK UUID reaches the next handler as the same
   `Uuid`. Two requests with the same non-UUID header and one with no header
   each get a distinct generated UUID. The second case guards against shared or
   attacker-chosen trace values.
   [`propagatesTheSdkRequestId`](../../server/src/jsTest/kotlin/com/zegreatrob/coupling/server/express/middleware/TracerTest.kt#L14) ·
   [`replacesUnstructuredRequestIdsWithDistinctGeneratedIds`](../../server/src/jsTest/kotlin/com/zegreatrob/coupling/server/express/middleware/TracerTest.kt#L25).
3. **Action · LoggingActionPipe and Logging · JsonFormatter.** A successful
   action keeps its legacy message. Its structured formatter output has exactly
   the six command keys, the pipe's trace, and a JSON-number duration equal to
   the in-process value. The plain formatter omits them. A cancelled action
   yields one terminal with outcome `cancelled`, a measured duration, and no
   error record. An ordinary failure propagates the original exception, logs
   one diagnostic error, and writes one timed `error` terminal. Two overlapping
   calls to the same action on one trace produce two invocation IDs, and each
   ID's start pairs with its own end.
   [`completedActionsExposeTypedFieldsAndKeepTheirFormattedMessage`](../../libraries/action/src/jsTest/kotlin/com/zegreatrob/coupling/action/LoggingActionPipeTest.kt#L25) ·
   [`cancellationPropagatesWithoutLoggingAnError`](../../libraries/action/src/jsTest/kotlin/com/zegreatrob/coupling/action/LoggingActionPipeTest.kt#L76) ·
   [`ordinaryFailureIsLoggedAndPropagates`](../../libraries/action/src/jsTest/kotlin/com/zegreatrob/coupling/action/LoggingActionPipeTest.kt#L112) ·
   [`overlappingCallsToTheSameActionPairByInvocationOnOneTrace`](../../libraries/action/src/jsTest/kotlin/com/zegreatrob/coupling/action/LoggingActionPipeTest.kt#L138).
4. **CloudWatch and Ops · queries.** No automated test covers the Lambda
   envelope or Logs Insights parsing. The production check in the Outcome
   below is the evidence for that boundary.

## Outcome

Server command records now carry typed timing, outcome, invocation, and trace
fields through ordinary runtime output. Operators can query them locally with
`jq` and in CloudWatch Logs Insights without a collector or log parsing beyond
the documented envelope extraction.

- **Local evidence.** The documented `jq` queries found 1,944 successful
  `PartyQuery` terminals in a 30-minute local integration window. All had a
  numeric duration, and the coverage query reported no gaps. A selected trace
  matched one `RequestLogger` record. Local health requests kept a valid
  request UUID and replaced an invalid header with a generated one.
- **Production check (2026-12-07).** Release `1.1.986` (`b40e92519`), deployed by
  [Actions run 47887123401](https://github.com/robertfmurdock/Coupling/actions/runs/47887123401),
  updated `coupling-server-prod-api` at 18:27Z. Logs Insights over the
  preceding 3 days matched 351 `PartyQuery` terminal records. In the raw record for the
  18:28:15.938Z terminal, `structuredProperties.command_duration_ms` is the
  unquoted JSON number `0.103` with outcome `success`. Filtering by its
  invocation ID returned exactly its start and end. Filtering by its trace ID
  returned 9 `PartyQuery` and 1 `PartyListQuery` invocations, each with one
  terminal. A trace-ID search matched one `RequestLogger` record:
  `POST /api/graphql` with status 200 and duration 1.75s. This meets the
  pass condition.
- **Observation, not pursued.** In that production trace, the nine
  `PartyQuery` commands each took about 0.1 ms, while the request took 1.75 s.
  A sandbox trace on 2026-12-05 showed five `PartyQuery` commands of about 40
  ms each in one request. The queries make this kind of repeated dispatch
  visible. [CPL-92](../work/CPL-92-GRAPHQL_REQUEST_TIME_OUTSIDE_COMMANDS.md)
  follows up on it, along with the request time spent outside commands.
- **Limits.** Command records carry no release field. Compare releases by
  deployment window. Log group retention is unset (never expire). The
  CloudWatch envelope check uses only the deployed API Lambda's text format.

Follow-up: [CPL-92](../work/CPL-92-GRAPHQL_REQUEST_TIME_OUTSIDE_COMMANDS.md).

## Execution Log

- 2026-11-30 — [`5032c4440`](https://github.com/robertfmurdock/Coupling/commit/5032c4440)
  Slice 1: the server installs the structured formatter at startup. Action
  events carry `StructuredLogFields`, and client log capture keeps its previous
  output by formatting without the payload.
- 2026-11-30 — [`3e94d1b44`](https://github.com/robertfmurdock/Coupling/commit/3e94d1b44)
  Slice 2: each action execution has an invocation ID and monotonic timing.
  Error and cancellation terminals are now timed and carry an explicit outcome.
- 2026-11-30 — [`a4ee4747c`](https://github.com/robertfmurdock/Coupling/commit/a4ee4747c)
  Slice 3: the tracer accepts only UUID request IDs.
- [`28bd8ff37`](https://github.com/robertfmurdock/Coupling/commit/28bd8ff37) ·
  [`598635daf`](https://github.com/robertfmurdock/Coupling/commit/598635daf)
  Published the queries and the local evidence. The remaining check was bounded
  to one production query after a normal release.
- 2026-12-07 — The production check passed on release `1.1.986`. The closeout
  review traced the component provenance and tests and found no in-scope
  changes. The card was archived.
