# CPL-70 — Try an Express WebSocket runner for local development

**Work card protocol: 2**

## Goal and constraints

Give Coupling contributors documented, opt-in Gradle commands to start and stop
the app on Express + `ws` and run every existing test that requires a running Coupling server against it. Use the
experiment to decide whether Coupling can replace Serverless Offline locally.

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

Start with `:e2e:e2eRun`, `:sdk:jsNodeTest`, and `:sdk:jvmTest`. Trace test
task dependencies, endpoint configuration, and code that launches a server
directly to find the rest. Record each server-dependent test entry point and
its experimental invocation. The opt-in verification command must cover the
complete inventory, including tasks that also contain tests that run without
a server.

## Safe slice sequence

1. **Opt-in HTTP startup and browser smoke test.** The server module owns the
   Express startup. The root build owns the experimental Compose lifecycle,
   and each test module owns its opt-in invocation. Reuse existing runners,
   configuration, and filters. Wire the full test inventory in this slice so
   contributors can run individual suites or the complete set. Begin with an HTTP smoke check that proves the
   responding instance is the experimental server. Before wiring it, the check
   should fail because the endpoint is unavailable or identifies the default
   backend. This slice gives contributors a usable HTTP baseline for diagnosing
   the socket migration.
2. **WebSocket lifecycle and comparison.** The server module owns the local
   transport and shares the relevant application behavior with Lambda. Start
   with the same authenticated browser scenario on the current stack and the
   experiment. Expect the baseline to pass and the HTTP-only experiment to fail
   at upgrade or initial-state delivery. Use an existing scenario where it
   covers the flow and extend coverage only for a concrete gap. This slice
   makes the experimental runner useful for collaborative workflows.

The Gradle entry points support repeated local comparisons by contributors.
Document invocation, configuration, test filtering, port use, and teardown.
Keep one-off diagnostics temporary. Follow the shared
[delivery and closeout procedure](../context/WORK_CHECKLIST.md#resume-deliver-and-close).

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

## Acceptance evidence

- From a clean checkout with the usual local test configuration, the documented
  commands start the experimental stack, run the complete server-dependent
  test inventory against it, and stop only that stack. Verify every baseline
  test case ran and passed with the experiment selected. Use fresh test results
  from both backends, compare executed test cases, and capture which backend
  served each run. Filters, cached results, and skipped cases cannot satisfy
  this completion gate.
- Show that a rejected upgrade creates no party connection. With two authorized
  clients, show initial state on connect, an update delivered to the other
  client, and updated presence when one disconnects. Run the same behavior checks
  against Serverless Offline and record any differences.
- Inspect the default check and release task dependencies for experimental
  startup or test wiring. Run the normal `./gradlew check` with the experiment
  off and confirm its browser tests used Serverless Offline.
- Review the local-only code by file and entry point. For each piece, record
  the local capability it supplies and why the deployed flow cannot supply it.
  Confirm the deployed entry points cannot select the local transport and that
  the experiment introduces no second implementation of application behavior.
- Record conditions, sample counts, median and range for startup and each
  suite, and the absolute and percentage change versus Serverless Offline.
  Flag improvements or regressions that stand out from run-to-run variation
  and report inconclusive comparisons as such.
- Record whether the local runner is worth keeping based on the performance
  findings and any behavior gaps.
