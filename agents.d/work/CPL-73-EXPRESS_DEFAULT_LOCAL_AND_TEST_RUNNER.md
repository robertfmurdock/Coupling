# CPL-73 — Use Express for local development and integration tests

**Work card protocol: 2**

## Goal and constraints

Make the Express + `ws` runner proven in
[CPL-70](../work_completed/CPL-70-EXPRESS_WEBSOCKET_LOCAL_RUNNER.md) the
standard Coupling server for local development, CI tests, and the checks
that precede a release. Preserve the deployed Lambda entry points,
infrastructure, packaging, and deployment task behavior. This change can
ship regardless of which tool packages and deploys the AWS stacks.

## Feature flow

- **Contributor or CI → Gradle → Compose.** Normal startup and test entry
  points build and mount the server and client outputs, start Express,
  Caddy, and local DynamoDB, and wait for HTTPS readiness. Keep the existing
  local URLs, certificate trust, configuration, and data lifecycle.
- **Browser or SDK → Caddy → Express.** HTTP routes use the shared application.
  WebSocket upgrades, frames, and closes use the local adapter and existing
  authentication, commands, queries, and broadcasts. The SDK Node and JVM
  tasks, browser E2E, visual evidence capture, and Welcome performance
  measurement select the same runner through their normal entry points.
- **Release checks → local Express → existing deploy path.** The test stack
  has no Serverless Framework credential dependency. Packaging and
  deployment continue through the existing release entry points and use
  whatever deployment credentials their implementation requires.

## Acceptance evidence

- The normal Compose up and down tasks start and stop the expected stack.
  The HTTPS smoke check proves runner identity, and a subsequent start is
  usable with the documented certificate and local configuration.
- The normal `./gradlew check` and standalone SDK Node, SDK JVM, and browser
  E2E entry points exercise Express without a runner flag. Existing tests
  cover authenticated HTTP and WebSocket rejection, initial state, broadcast,
  and disconnect. Verify the normal visual evidence and performance entry
  points reach the same stack.
- A release dry run confirms local checks select Express while packaging and
  deployment still select their existing AWS path. Verify that local startup
  and tests never resolve the Framework access key, including through a
  shared SSM parameter batch.

## Plan

1. **Switch normal entry points and retire Offline.** Promote the Express
   Compose lifecycle, readiness and certificate handling to the default path.
   Route direct local startup, SDK, E2E and capture tasks through that path.
   Remove the experimental selector and duplicate Compose wiring together
   with the Offline-only dependencies, startup code, image build wiring, and
   instructions whose last use this slice removes. Check remaining deployment
   consumers before removing shared config, npm packages, or credentials.
   Apply the [last-use rule](../../AGENTS.md#contribution-protocol). Use the
   normal validation and [closeout procedure](../context/WORK_CHECKLIST.md#resume-deliver-and-close).

## Execution log

- CPL-70 demonstrated the required local application behavior and faster
  readiness with Express. The experiment left the default callers on
  Serverless Offline. This card promotes the proven runner through those
  callers.
