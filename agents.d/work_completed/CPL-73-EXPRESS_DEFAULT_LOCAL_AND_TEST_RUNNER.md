# CPL-73 — Use Express for local development and integration tests

**Work card protocol: 2**

## Goal and constraints

Make the Express + `ws` runner proven in
[CPL-70](./CPL-70-EXPRESS_WEBSOCKET_LOCAL_RUNNER.md) the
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

## Outcome

Express owns the normal Compose lifecycle, including direct startup, endpoint
tests, visual evidence and Welcome performance. Serverless Framework owns AWS
packaging and deploy through the existing stage tasks. CPL-74 owns the separate
[deployment migration](../work/CPL-74-DIRECT_CLOUDFORMATION_DEPLOYMENT.md).

## Execution log

- CPL-70 demonstrated the required local application behavior and faster
  readiness with Express. The experiment left the default callers on
  Serverless Offline. This card promotes the proven runner through those
  callers.
- The former default returned HTTP 200 without the Express identity header.
  The Express cutover reused the existing Compose project, Caddy CA and
  published ports. The first startup removed the old Offline container, and
  HTTPS returned `X-Coupling-Runner: express-local` with the existing CA.
- The root Compose task was the last consumer of the Offline image and the only
  consumer of the mixed Stripe/Framework SSM batch. Removed the image build
  and registry workflow, Offline Gradle startup, npm plugins, and batch helper.
  Reference scans found no remaining Offline consumers in active build, CI, or
  runtime paths. The deployment convention is the sole production caller of
  the Framework key helper.
- The `check release` dry run selected `:composeUp` and `:localExpressSmoke`
  for integration tests and the existing Serverless warmup, package, prune,
  and deploy tasks for the AWS stages.
- `:composeDown` removed Express, Caddy, and DynamoDB. The full check then
  recreated the stack and verified HTTPS with the existing CA. Standalone SDK
  Node and JVM runs covered WebSocket rejection, initial state, broadcast, and
  disconnect. The standalone browser check saved an authenticated party edit.
- The normal visual evidence command completed a 1280×900 capture with the
  default browser selection. The optional installed-Chrome override returned
  a fixed 756×413 screenshot and completed at that measured viewport. Welcome
  performance recorded six samples. Both entry points verified Express over HTTPS.
- [CPL-75](../work/CPL-75-SEPARATE_LOCAL_SERVER_ARTIFACT.md) tracks separating
  the standalone adapter from the Lambda artifact while sharing application
  behavior.
