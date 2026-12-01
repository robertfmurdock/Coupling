# CPL-70 — Try an Express WebSocket runner for local development

**Work card protocol: 2**

## Goal and constraints

Give Coupling contributors opt-in Gradle commands to start and stop the app on
Express + `ws` and run every test suite that requires a running Coupling server.
Use the experiment to decide whether Coupling can replace Serverless Offline locally.

Preserve the existing Serverless Offline startup and the normal
`./gradlew check`, `:e2e:e2eRun`, CI, packaging, and release paths. The experiment
must be selected explicitly and must stay out of those task graphs. AWS deployment,
Lambda packaging, and production routing are outside this card.

Keep code that runs only locally to the absolute minimum. Reuse the deployed
authentication, message handling, commands, queries, and payload serialization.
Keep local-only code at the startup, socket transport, and test orchestration
boundaries. Mark it explicitly in source paths or entry point names and in
the run instructions. Wire it through the opt-in entry point so deployed
handlers never select it.

## Feature flow

Today, [Compose](../../docker-compose.yml) and [Caddy](../../Caddyfile) expose the
Serverless Offline HTTP and socket endpoints. The [browser test task](../../e2e/build.gradle.kts)
starts that stack through `:composeUp`, as do the
[SDK's JS and JVM test tasks](../../sdk/build.gradle.kts). Reuse the existing
test runners and fixtures with a separate startup dependency and observable
backend identity. Give the experimental stack its own Compose project and storage. If it
uses the same host ports, fail clearly on a conflict and leave the running stack
alone.

- **HTTP** — Browser → Caddy → existing Express application from
  [Main.kt](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/Main.kt).
- **Connect** — Browser upgrade → local socket adapter → shared authentication
  and `ConnectPartyUserCommand`. Reject unauthorized upgrades. Once the accepted
  socket can receive data, deliver the initial state using the existing
  `ConnectionsQuery` behavior.
- **Update** — Browser frame → existing message decoding and `ReportDocCommand`
  → `BroadcastAction` → local delivery by connection ID. Verify broadcasts
  initiated by HTTP actions reach local sockets too.
- **Disconnect** — Socket close → `DisconnectPartyUserCommand` → broadcast the
  updated state to remaining clients and release the local socket entry.

Use [the Lambda handlers](../../server/src/jsMain/kotlin/Handler.kt) as the
reference for auth, payloads, and dispatch. The local adapter owns the socket
registry and delivery timing. The AWS adapter continues to use the Management
API and the async `notifyConnect` Lambda. Both adapters call the same
application flow at the existing command and query boundaries, including
preparation of the initial state, message dispatch, and disconnect cleanup.
The local adapter handles when and how bytes reach a socket.

## Test inventory

| Suite | Default invocation | Experimental invocation |
| --- | --- | --- |
| Browser E2E | `./gradlew :e2e:e2eRun` | `./gradlew -PcouplingLocalExpress :e2e:e2eRun` |
| SDK Node | `./gradlew :sdk:jsNodeTest` | `./gradlew -PcouplingLocalExpress :sdk:jsNodeTest` |
| SDK JVM | `./gradlew :sdk:jvmTest` | `./gradlew -PcouplingLocalExpress :sdk:jvmTest` |

Both SDK tasks also contain tests that do not call the Coupling endpoint. The
browser diagnostics tests launch their own fixture server. DynamoDB repository
tests use their own Compose service. Visual evidence capture and Welcome
performance measurement depend on the application stack and are separate from
the test suites.

## Safe slice sequence

1. **Opt-in HTTP startup and browser smoke test.** The server module owns the
   Express startup. The root build owns the experimental Compose lifecycle,
   and each test module owns its opt-in invocation. Reuse existing runners,
   configuration, and filters. Wire the full test inventory in this slice so
   contributors can run individual suites or the complete set. The HTTPS
   preflight requires a healthy response with `X-Coupling-Runner: express-local`.
   Serverless Offline should fail the identity assertion. Run the existing
   `canSaveEditsCorrectly` browser scenario to exercise login, HTTP reads, and a
   write through the experimental stack. Socket-dependent scenarios begin
   passing when the second slice adds local upgrades and delivery.
2. **WebSocket lifecycle and comparison.** The server module owns the local
   transport and shares the relevant application behavior with Lambda. Start
   by running the existing SDK `WebsocketTest` suite and an authenticated browser
   pairing flow on both backends. Expect the HTTP-only runner to fail at upgrade
   or initial-state delivery. Extend the existing coverage for any missing
   rejection or cleanup behavior before wiring the new transport.

Follow the shared
[delivery and closeout procedure](../context/WORK_CHECKLIST.md#resume-deliver-and-close).

## Run locally

Use the [usual SDK and browser test credentials](../context/TESTING.md#local-integration-environment),
Docker Compose, and `curl` 7.84 or later. The experimental
startup reads the same local deployment settings and Stripe SSM parameters.

- `./gradlew :localExpressComposeUp` starts Express, Caddy, and an in-memory DynamoDB.
- `./gradlew :localExpressSmoke` starts the stack if needed and prints the
  backend identity for the HTTPS health response.
- `./gradlew -PcouplingLocalExpress :e2e:e2eRun --tests 'canSaveEditsCorrectly'`
  runs the focused browser smoke. Each individual suite keeps its usual
  `--tests` filter. `./gradlew -PcouplingLocalExpress :localExpressTest` runs
  all three suites with the experimental backend.
- `./gradlew :localExpressComposeDown` stops the `coupling-local-express` project.
  DynamoDB state is ephemeral. Caddy stores its experimental CA under
  `~/caddy_data_local_express`, where the HTTPS preflight and JVM tests read it
  directly.

The experiment uses the standard `localhost`, `static.localhost`,
`cli.localhost`, and `socket.localhost` names on host ports 80 and 443. Free
those ports before starting it. On a port conflict, the Gradle Compose plugin
cleans up the experimental containers and the existing stack stays running.
Stop and start the stack after changing server code so Node reloads the
assembled bundle.

## HTTP baseline evidence

Serverless Offline returned HTTP 200 at `/api/health` without the runner
header. The isolated stack returned HTTP 200 with `express-local` through
Caddy at both `/api/health` and `/`. Its Welcome page rendered in Chromium
with Vite assets from `static.localhost`. The Gradle preflight verified the
same backend identity on the standard HTTPS port using the experimental CA.
The existing `canSaveEditsCorrectly` browser scenario exercised an authenticated
party edit on both backends. The Node and JVM `SdkPartyTest` reports contained
the same passing cases on both backends. The full-suite comparison below confirms case parity.

The release dry run selected the default `:composeUp`. Explicitly requesting
`:check` with the experiment selected was rejected. The experimental teardown
removed its containers and network while preserving the default server and
DynamoDB containers.

Compose startup tracks the producer-owned server executable and client browser
directories as inputs. The existing runners share a lazy backend selection
and bypass result caching for Express so a comparison exercises the live stack.

## WebSocket test coverage

The SDK `WebsocketTest` suite is the behavior comparison for both backends.
Each scenario arranges its connections in setup, exercises one transition, and
releases every socket and party it opened in teardown. Its rejection and
crash scenarios had passed without demonstrating their claims:

- The unauthenticated scenario still targeted the socket path that was removed
  in 2021, so the route itself rejected it. It now upgrades on
  `/api/websocket` without a token, and an authorized client then sees
  presence of one.
- The authorization scenario connected to a party that was never saved. Now
  the alternate SDK user owns the party, the primary user is rejected, and the
  owner then sees presence of one. If `UserIsAuthorizedWithDataAction` always
  authorizes, the new scenario fails and the old one passes.
- The non-existent-route and immediate-close scenarios checked only their own
  socket. Each now opens a new connection afterward. If the local runner throws
  from its close handler or its unknown-route branch, Node crashes. The new
  probes fail with 502 and the old assertions passed.
- A scenario now covers a client-sent pair assignment update reaching another
  client.

`BroadcastAction` disconnects any connection whose delivery fails. Presence
therefore heals on the next broadcast even when socket-close cleanup is
missing, so the immediate-close probe cannot detect lost cleanup. Removing the
local runner's disconnect cleanup fails
`whenConnectionClosesOtherConnectionsGetMessageWithNewCount`, which remains
the evidence for that behavior.

All `WebsocketTest` cases passed on Node and JVM against both Serverless
Offline and Express + `ws`, with no behavior differences between backends.

## Closeout review

- `server/local-express/start.cjs` loads the existing local settings and
  selects the standalone runner. Both standalone modes use `startDeferred`
  for HTTP startup and readiness signaling. With the explicit local flag,
  `Main.kt` adds the socket listener and supplies its communicator to HTTP
  requests so application broadcasts reach the same sockets. Lambda and
  Serverless Offline use the deployed entry points.
- `LocalWebSocketServer.kt` owns HTTP upgrades, the in-memory connection
  registry, and the timing of frame delivery and cleanup. An API Gateway
  Management API client cannot deliver to these local sockets. The adapter
  translates upgrades, frames, and closes into AWS-shaped events and calls
  all four handlers in `Handler.kt` that the deployment names. Startup passes
  those functions as typed references in `WebSocketHandlers`. The handler
  return types describe the plain JavaScript responses Lambda receives.
  The adapter reuses the Kotlin Node bindings for upgrades, events, buffers,
  and query parsing, with the remaining `ws` declarations in `external.ws`.
  The connect handler runs the same `serverless-http` translation and authentication
  middleware. The handlers use the in-process communicator from an explicit
  local context, and the adapter calls `notifyConnect` once the socket can
  receive frames. Deployed invocations use API Gateway delivery and Lambda
  notification.
- `docker-compose.local-express.yml` supplies an isolated Compose project and
  DynamoDB instance. It reuses the existing Caddy routes through the
  `serverless` network alias. The Express Caddy instance keeps its own CA on the
  host for repeat runs. The Express app and Caddy health probes use the
  Serverless app probe settings of a two second interval and one second timeout.
- The root Gradle build owns startup and the HTTPS identity probe. Server
  and client publish the mounted directories as outputs, and the SDK and E2E
  tasks reuse their normal runners. Express bypasses the test result cache per
  invocation so it executes the live suites. The default `check release` dry
  run selected `:composeUp` and `:caddyComposeUp` and contained no Express
  startup or test tasks.

The [production code style playbook](../context/PLAYBOOK_CODE_STYLE.md#design)
captures the design principle behind this refactor. Route traffic through the
same implementation where practical, evaluate each rule at its owning boundary,
and pass the decision forward.

## Test performance comparison

Compare Serverless Offline and Express + `ws` on the same revision and machine.
Time each endpoint test suite from the inventory separately, including SDK JS
and JVM, and time the browser E2E suite separately. Use the same fixtures,
browser, Gradle settings, and test concurrency for both backends.

Measure stack startup to readiness from a stopped stack, then measure full
suite execution with the stack already running. Start from equivalent fixture
state for each run. Warm up once, then alternate backends for five measured
runs each. Reuse existing Gradle and test timing reports where possible.
Ensure every timed run executes the same cases and records its backend.
If a suite slows down, use task and test reports to check where the time went,
including fixture setup, endpoint calls, and browser waits where those timings
are available.

The comparison ran on one Mac using installed Chrome 158.0.8127.91 and an
outside-sandbox Gradle daemon. It reused built bundles and existing Caddy CAs,
recreated the Compose containers between backends, and ran the SDK and E2E
suites with identical arguments except for the backend selector. A temporary
Gradle init script forced fresh execution of the three suite tasks. The HTTPS
health response identified Express on the experimental runs and lacked that
runner header on the Serverless runs.

Startup uses the Compose up task duration from a stopped stack and includes
each project's health checks. Both stacks returned HTTPS 200 after startup.
The suite timings use Gradle task durations with the stack already running,
including runner setup and teardown. XML reports verify case parity and help
distinguish time spent in cases from test process overhead.

Five measured runs per backend alternated after a warmup on each. All runs
executed identical test case names with no skips or failures.

| Measurement | Serverless Offline median (range), s | Express median (range), s | Express change |
| --- | ---: | ---: | ---: |
| Compose readiness | 9.17 (9.05–9.46) | 5.52 (5.38–5.63) | −3.65 s (−39.8%) |
| SDK Node | 19.79 (18.68–21.06) | 18.54 (17.32–22.28) | −1.25 s (−6.3%) |
| SDK JVM | 17.66 (16.77–18.70) | 16.36 (15.76–17.20) | −1.30 s (−7.4%) |
| Browser E2E | 45.81 (41.51–49.31) | 42.63 (39.11–46.34) | −3.17 s (−6.9%) |

Express reached readiness faster in every pair. That measures the configured
stacks, including different DynamoDB probe intervals. All three suite timing
ranges overlap. Test case durations showed the same direction at the median,
so runner setup does not appear to be masking a slowdown. These workloads
showed no sign of a substantial penalty accumulating across requests. They
do not establish per-request latency or throughput under load.

## Decision

Keep Express as an opt-in local runner. It covers the same HTTP and WebSocket
behavior in the existing suites and starts faster on the measured machine.
Keep Serverless Offline as the default for contributor checks and release
verification. The normal `./gradlew check` passed outside the sandbox on
Serverless Offline. Experimental teardown removed its containers and network,
and the comparison ended by restoring the default stack.
