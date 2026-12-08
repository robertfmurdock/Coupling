# CPL-100 — Run independent local stacks from separate checkouts

**Work card protocol: 3**

## Time

**Revised remaining-work estimate (2026-12-08; low confidence): 1 day.** This is
a current estimate, not an initial estimate. Assumes two local stacks can share
existing authentication configuration and an override can be threaded through
the current Gradle, Compose, Caddy and test paths. Browser Auth0 origin behavior
and simultaneous full checks are unverified and could add time. CPL-73’s short
request-to-integration interval reused an established runner and is a
lower-scope comparison. The earlier remaining-work range is preserved in Git
history.

See the [timing evidence](../research/work-card-timing-retrospective.md); the
available intervals are not calibrated forecasts.

## Goal and Constraints

Two checkouts (for example, worktrees used by concurrent agents) cannot run
`./gradlew check` at the same time. Both root and
`libraries/repository/dynamo` hard-code the compose project `Coupling-root`,
so the second checkout's `composeUp` recreates the first checkout's
`express` and `caddy` containers from its own sources mid-run. Observed on
2026-12-08 during CPL-99: `sdk:jsNodeTest` failed with `null` server
responses while another checkout's stack was up, then passed on rerun when
nothing else was running.

Let a checkout choose its compose project name and host ports so that two
stacks run side by side. Defaults must keep today's behavior: project
`Coupling-root` and ports 80, 443, 3000 and 8000. CI does not change.

## Findings

- Host ports are published in `docker-compose.yml`: caddy `80`/`443`,
  express `3000` and dynamo `8000`.
- The HTTPS port is implicit in many places that would need to follow an
  override:
  - The express environment in `docker-compose.yml`: `PUBLIC_URL`,
    `CLIENT_URL`, `CLIENT_ASSETS_URL`, `CLI_URL` and `WEBSOCKET_HOST`.
  - The `Access-Control-Allow-Origin` values in `Caddyfile`. Site addresses
    can stay as they are, since Caddy still listens on 443 inside the container.
  - `sdk/src/commonTest/.../AuthorizedSdk.kt` (`baseUrl`),
    `sdk/build.gradle.kts` (`endpointUrl`) and `WebsocketTest.kt`.
  - `e2e/build.gradle.kts` (`baseUrl`, `BASEURL`), `CaptureFixture.kt` and
    `NetworkTotalsTest.kt`.
  - `localExpressSmoke` in the root `build.gradle.kts`.
- Dynamo is reached through `LOCAL_DYNAMO_URL` or the
  `http://localhost:8000` default in `DynamoDbProvider.kt`.
- Test logins use the Auth0 password grant with the audience identifier
  `https://localhost/api`. That is an identifier, not an address, so a
  different host port does not require Auth0 tenant changes. Whether the
  browser client's Auth0 SPA token refresh accepts a non-default origin is
  unverified.

## Feature Flow

```
gradle property couplingLocalStack (or env) → project name + port set
  └─ dockerCompose { setProjectName(...) ; environment(ports) }  (root + dynamo)
  └─ docker-compose.yml  "${COUPLING_HTTPS_PORT:-443}:443" …
  └─ express env URLs, Caddy CORS origins
  └─ test tasks receive the base URL / dynamo URL as environment
```

## Acceptance Evidence

- With defaults, `./gradlew check` behaves as today and CI is unchanged.
- Two checkouts with different overrides run `./gradlew check` at the same
  time, and both pass.

## Plan

1. Make the compose project name overridable for both compose
   configurations. On its own, this turns silent container takeover into a
   clear port-conflict failure.
2. Thread host-port overrides through compose, the express URLs, Caddy CORS
   headers and test base URLs, using one source for the derived base URL.
3. Document the override in the local environment guide
   (`agents.d/context/TESTING_LOCAL_ENVIRONMENT.md`).

## Execution Log

- 2026-12-08: Card opened from the CPL-99 concurrent-checkout collision.
