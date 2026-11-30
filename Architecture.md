# Architecture

## Typical Loading Sequence

```mermaid

sequenceDiagram
    participant Browser
    participant API
    participant S3 Bucket
    participant Client
    Browser->>API: get index.html
    API->> S3 Bucket: GET $COUPLING_ASSETS_URL/index.html
    API->>API: inject client configuration
    API-->>Browser: 
    Browser->> S3 Bucket: download client assets
    Browser->>+Client: init Client
    Client->>Auth0: check auth, get access token
    Client->>API: query GraphQL for data (access token)
    Client->>Browser: render current route
    
```

## Query server command logs

Server command lifecycle records are written at INFO. In the JSON record,
`structuredProperties` contains these fields.

| Field | Meaning |
| --- | --- |
| `command_action` | Stable action class name |
| `command_phase` | `start` or `end` |
| `command_trace_id` | Shared UUID for correlation with the server request. The tracer preserves valid UUIDs supplied via `X-Request-ID` and generates one for missing or malformed values. |
| `command_invocation_id` | UUID for one action execution, shared by its two phases |
| `command_outcome` | Terminal outcome, one of `success`, `error`, or `cancelled` |
| `command_duration_ms` | Terminal elapsed milliseconds from a monotonic clock, as a JSON number |

Use the invocation ID to pair events when commands repeat, nest, or overlap on
one trace. Use terminal records as the denominator for outcome rates. Ordinary
diagnostic errors have a separate log entry and do not count as another terminal.
Keep request latency separate from command latency. A window boundary, process
exit, filtering, or retention can leave either phase absent. Check coverage
before comparing latency or outcome rates.

### Local Serverless output

This query reads the last 30 minutes of the running Compose stack. Percentiles
use nearest rank over numeric terminal samples. The rates use all observed
terminals for each operation, including any with missing duration.

```sh
docker compose -p coupling-root logs --since=30m --no-color --no-log-prefix serverless |
jq -Rnc '
  def pct($q): sort | if length == 0 then null else .[(length * $q | ceil) - 1] end;
  [inputs | fromjson? | .structuredProperties | select(.command_invocation_id != null)] as $events
  | [$events[] | select(.command_phase == "end")] as $ends
  | {
      by_operation_and_outcome: ($ends | group_by([.command_action, .command_outcome]) | map(
        [.[] | .command_duration_ms | select(type == "number")] as $ms
        | {operation: .[0].command_action, outcome: .[0].command_outcome,
           terminals: length, timed: ($ms | length),
           p50_ms: ($ms | pct(0.50)), p95_ms: ($ms | pct(0.95))}
      )),
      rates_by_operation: ($ends | group_by(.command_action) | map(
        length as $n
        | {operation: .[0].command_action, terminals: $n,
           error_rate: ([.[] | select(.command_outcome == "error")] | length / $n),
           cancellation_rate: ([.[] | select(.command_outcome == "cancelled")] | length / $n)}
      )),
      coverage_issues: ($events | group_by(.command_invocation_id) | map(
        {invocation: .[0].command_invocation_id, operation: .[0].command_action,
         starts: ([.[] | select(.command_phase == "start")] | length),
         terminals: ([.[] | select(.command_phase == "end")] | length),
         timed: ([.[] | select(.command_phase == "end"
                               and (.command_duration_ms | type) == "number")] | length)}
        | select(.starts != 1 or .terminals != 1 or .timed != .terminals)
      ))
    }'
```

To follow one request, set the trace UUID below to a value from a command record
or the SDK request header. The output shows each command phase and the count of
matching request records. An SDK cannon can reuse a trace across HTTP requests.
Use timestamps to narrow the matches when investigating one request.

```sh
docker compose -p coupling-root logs --since=30m --no-color --no-log-prefix serverless |
jq -Rnc --arg trace '123e4567-e89b-12d3-a456-426614174000' '
  [inputs] as $lines
  | {
      commands: [$lines[] | fromjson? | .structuredProperties
                 | select(.command_trace_id == $trace)],
      request_records: ([$lines[] | select(contains("[RequestLogger]")
                                          and contains("traceId=" + $trace))] | length)
    }'
```

### CloudWatch Logs Insights

Select the API Lambda log group and a bounded time window. For release
comparisons, use comparable windows from the corresponding deployments and
record the release and sample sizes with each result. The Lambda log group
identifies the function and stage. Command records have no release field.
The Lambda text envelope may prefix the application JSON. [AWS Lambda Node.js logging](https://docs.aws.amazon.com/lambda/latest/dg/nodejs-logging.html)

Start with this extraction query, then append one of the aggregations below.

```text
parse @message /(?<record>\{"level":.*\})\s*$/
| fields jsonParse(record) as event
| fields event.structuredProperties.command_invocation_id as invocation,
         event.structuredProperties.command_action as operation,
         event.structuredProperties.command_phase as phase,
         event.structuredProperties.command_outcome as outcome,
         event.structuredProperties.command_duration_ms as duration_ms
| filter ispresent(invocation)
```

**Latency and sample sizes**

```text
| filter phase = "end"
| stats count(*) as terminals, count(duration_ms) as timed,
        pct(duration_ms, 50) as p50_ms, pct(duration_ms, 95) as p95_ms
        by operation, outcome
```

**Outcome rates**

```text
| filter phase = "end"
| stats count(*) as terminals, sum(if(outcome = "error", 1, 0)) as errors,
        sum(if(outcome = "cancelled", 1, 0)) as cancellations by operation
| fields errors / terminals as error_rate,
         cancellations / terminals as cancellation_rate
```

**Missing or duplicate phases and missing duration**

```text
| stats sum(if(phase = "start", 1, 0)) as starts,
        sum(if(phase = "end", 1, 0)) as terminals,
        sum(if(phase = "end" and ispresent(duration_ms), 1, 0)) as timed
        by operation, invocation
| filter starts != 1 or terminals != 1 or timed != terminals
```

**One request**

```text
fields @timestamp, @message
| filter @message like /123e4567-e89b-12d3-a456-426614174000/
| sort @timestamp asc
```
