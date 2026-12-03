# CPL-75 — Keep the local server adapter out of Lambda packages

**Work card protocol: 2**

## Goal and constraints

Build one production JavaScript bundle. Package it for Lambda and load the
same bundle from a local-only wrapper. Keep local startup, readiness signaling,
the WebSocket listener, the in-process socket registry and their exclusive
dependencies in the wrapper. Preserve the local Gradle entry points, deployed
handler exports, routes and configuration. This work follows
[CPL-73](CPL-73-EXPRESS_DEFAULT_LOCAL_AND_TEST_RUNNER.md)
and can ship independently of
[CPL-74](../work/CPL-74-DIRECT_CLOUDFORMATION_DEPLOYMENT.md).

## Feature flow

- **Local Gradle → Compose → local wrapper → production bundle.** The wrapper
  loads local configuration, starts the listeners and supplies in-process
  socket delivery through a transport-neutral application interface.
- **Release Gradle → Lambda ZIP → production bundle.** The Lambda exports
  translate API Gateway invocations and supply AWS socket delivery and
  notification through the same application interface.
- **Both entry points → shared application.** Authentication, authorization,
  commands, queries and socket lifecycle rules have one implementation.
  Running the local stack and packaging Lambda consume the same build output.

## Acceptance evidence

- Inspect the Lambda ZIP and bundled module inventory. Verify that the bundle
  inside the ZIP matches the bytes the local wrapper loads, all configured
  handler exports load, and local startup, configuration, socket adapter and
  exclusive dependencies are absent. Exercise the normal package-only path.
- Verify that local transport selection happens in the wrapper. Test the
  Lambda adapter's event translation at its owning boundary. Run the existing
  SDK and browser suites through normal Compose startup, with the HTTPS
  identity check confirming Express.
- Compare the release task graph and generated handler mappings before and
  after the change. Run the full check before committing.

## Outcome

Compose and the Lambda ZIP consume the same server build. Compose supplies the
local WebSocket adapter and Lambda translates API Gateway events and supplies
AWS delivery. The SDK and browser suites exercised the Compose entry point
through the HTTPS identity check.

## Execution log

- CPL-73 made Express the default for local development and checks. The shared
  executable still contains standalone startup, and the Lambda handlers
  recognize `LocalSocketContext` to route socket delivery. A local wrapper
  around the deployed bundle and an explicit application interface address both
  couplings.
- Compose now loads the assembled application through a Node wrapper. The
  wrapper owns HTTP readiness, the socket listener, socket delivery and the
  pinned `ws` dependency. Both adapters use the shared Express routes and
  socket operations. Lambda selects AWS delivery and owns Gateway event
  translation and connect notification.
- The sandbox-stage ZIP contained the same `app.js` bytes that Compose mounts.
  Its module inventory excluded the local adapter and `ws`, including the
  Ktor JS engine's unused outbound WebSocket import. The five generated
  handler mappings and the release dry-run task selection matched the
  baseline. An extracted-package probe checked connection ID translation
  against a loopback API Gateway stub and verified query-token rejection.
- An existing healthy container can briefly lose its connection when Node's
  watcher reloads a rebuilt bundle. The HTTPS identity probe retries receive
  errors during that window.
- The local adapter now compiles from Kotlin/JS as its own Gradle artifact.
  Its `ws` dependency is declared in the workspace manifest and resolved
  through the Yarn lockfile. Compose runs the public Node image and mounts
  the adapter alongside the application bundle. The Lambda ZIP and the
  running Compose container still use the same `app.js` bytes.
- The local adapter binds Node through `kotlin-node` and `ws` through typed
  externals, as the removed in-server listener did. The application contract
  is typed at the `start` export. The adapter bundle waits for npm install and
  is ordered after the lockfile task rather than depending on it.
