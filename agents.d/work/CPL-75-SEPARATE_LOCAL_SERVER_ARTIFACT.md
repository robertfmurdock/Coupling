# CPL-75 — Keep the local server adapter out of Lambda packages

**Work card protocol: 2**

## Goal and constraints

Build one production JavaScript bundle. Package it for Lambda and load the
same bundle from a local-only wrapper. Keep local startup, readiness signaling,
the WebSocket listener, the in-process socket registry and their exclusive
dependencies in the wrapper. Preserve the local Gradle entry points, deployed
handler exports, routes and configuration. This work follows
[CPL-73](../work_completed/CPL-73-EXPRESS_DEFAULT_LOCAL_AND_TEST_RUNNER.md)
and can ship independently of
[CPL-74](CPL-74-DIRECT_CLOUDFORMATION_DEPLOYMENT.md).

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

## Plan

1. Trace the existing build output and the HTTP and socket operations shared
   by both entry points. Expose the smallest application interface that lets
   the wrapper supply a transport without passing local context through
   Lambda handlers.
2. Move local startup and transport into the wrapper. Wire Compose to load
   the production bundle from the same task output used by Lambda packaging.
   Prove the ZIP boundary and remove the superseded local wiring in the same
   slice.

## Execution log

- CPL-73 made Express the default for local development and checks. The shared
  executable still contains standalone startup, and the Lambda handlers
  recognize `LocalSocketContext` to route socket delivery. A local wrapper
  around the deployed bundle and an explicit application interface address both
  couplings.
