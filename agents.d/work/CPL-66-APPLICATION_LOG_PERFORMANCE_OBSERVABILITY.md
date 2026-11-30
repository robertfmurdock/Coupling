# CPL-66 — Diagnose runtime command performance from ordinary logs

**Work card protocol: 2**

## Goal and Constraints

Use ordinary server logs to investigate command latency, failures,
cancellations, and release differences with standard log queries. Scope the work
to command lifecycle events, their runtime serialization, and correlation with
the existing request path. Preserve action results, exception and cancellation
propagation, and existing log consumers. Use existing destinations and access.

[CPL-5](CPL-5-TEST_SUITE_PERFORMANCE_IMPROVEMENT_TASK.md) owns test runtime
improvements. [CPL-62](CPL-62-AUTHENTICATED_PERFORMANCE_CALIBRATION.md) owns
semantic route readiness and CDN assessment. Reuse any relevant changes that
have already landed. See the [observability contract](../context/ARCHITECTURE_CANONICAL.md#observability).

## Feature Flow

Exercise the Party Configuration page with an existing accessible party. Its
`PartyQuery` is a read operation that can be exercised today.

```text
PartyConfigPage requests GqlQuery(PartyQuery(partyId))
  → MasterCommander supplies the trace ID to LoggingActionPipe and the SDK
  → SDK sends the GraphQL request with X-Request-ID
  → Express Tracer sets request.traceId for RequestLogger and dispatch
  → PartyResolver dispatches the server PartyQuery through LoggingActionPipe
  → action events pass through JsonFormatter to existing runtime log output
  → operator groups records by operation and joins them by correlation ID
```

The server action pipe owns command elapsed time. The request logger provides request
context and a separate elapsed boundary. A trace may span several invocations,
including repeated or concurrent calls to the same command. This card ends at
ordinary server records and queries over supported outputs. The browser is a
caller for the request check. Client log capture and additional infrastructure
are outside its scope.

## Current Evidence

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

## Safe Slice Sequence

One contributor carries each slice across its affected boundaries.

1. **Expose typed command fields on the server.** Select command formatting at
   server startup. The action emitter supplies a structured payload alongside
   its legacy message fields. The formatter selects structured payloads by
   type and exposes them in `structuredProperties`. Exercise a successful
   command through the action pipe. Expect its formatted record to omit the
   numeric timing field before the change. Preserve legacy messages and
   delegate formatting of ordinary payloads to the server's existing formatter.
2. **Complete command timing in `libraries/action`.** Start the monotonic
   measurement and assign invocation identity at the existing action boundary.
   Extend the action-pipe scenarios for success, error, cancellation and
   overlapping or nested invocations on a shared trace. Expect missing failure
   and cancellation durations and ambiguous pairing on the current code. Verify
   that results and original failures propagate and diagnostic errors retain
   their existing behavior. Include any affected consumers in the same slice.
   This makes timing complete at the emitter boundary.
3. **Verify correlation and publish queries.** Use the existing SDK and server
   path to exercise the flow above. If the trace is lost or leaks between
   requests, fix it at the boundary where that occurs. Cover asynchronous
   propagation and concurrent request isolation there, expecting missing or
   shared correlation before the fix. Preserve existing request trust boundaries.
   Record verified coverage and publish the queries alongside the runtime
   logging contract. Use temporary probes under the
   [tooling lifetime guidance](../context/GRADLE_PLAYBOOK.md#tooling-purpose-and-lifetime).

## Acceptance Evidence

- Capture sanitized success, error and cancellation records from normal
  application execution. Show one timed terminal per completed invocation and
  numeric and boolean JSON types in raw runtime output and available collected
  output. Record observed event counts for a representative operation and verify
  the diagnostic error does not count as a second terminal.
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
- Use focused tests for the emitter, formatter and affected readers. Use normal
  CI and any authorized deployment health evidence for delivery. Those signals
  leave runtime typing, completeness and collection coverage to the record
  checks above. Follow the [shared delivery and closeout procedure](../context/WORK_CHECKLIST.md#resume-deliver-and-close).

## Observed Evidence and Remaining Work

- The [server log queries](../../Architecture.md#query-server-command-logs)
  found 1,944 successful `PartyQuery` terminals in a 30-minute local integration
  window. All had numeric duration. The invocation coverage query reported no
  gaps in that window. A selected `PartyQuery` trace matched one
  `RequestLogger` record. The sample establishes log shape and correlation.
- Local health requests preserved a valid request UUID and replaced an invalid
  header with a generated UUID before writing it to the request log.
- The action-pipe tests cover error and cancellation terminals. The local
  integration window contained successful terminals. Representative error and
  cancellation samples through the running service remain open.
- The deployed API Lambda uses the CloudWatch text log format. The documented
  Logs Insights queries completed against its log group, with zero records in
  the probe window. After an authorized release, run the same queries against
  new command records to verify field types and destination coverage. Record
  any level or retention limits observed there.
