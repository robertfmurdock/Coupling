# CPL-95 — Reject undecodable bearer tokens with 401 instead of a 500 stack trace

**Work card protocol: 3**

## Time

**Revised remaining-work estimate (2026-12-08; low confidence): 4 hours.** This
is a current estimate, not an initial estimate. Assumes the existing middleware
and endpoint tests can own the malformed-token fix without changing valid-token
behavior. Socket behavior, error-handler design and post-deployment probes may
expand the work; release authorization and deployment wait are not bounded.
CPL-98’s 20-minute integrated slice is materially smaller than this endpoint and
deployment change. The earlier remaining-work range is preserved in Git history.

See the [timing evidence](../research/work-card-timing-retrospective.md); the
available intervals are not calibrated forecasts.

## Goal and constraints

When a request carries a bearer token that can't be decoded as a JWT, the API
should respond 401 Unauthorized, as it already does when no token is sent.
Today it crashes in the JWT middleware and returns HTTP 500 with an HTML page
that includes the server's stack trace. Keep valid Auth0 and Coupling-issued
(HS256) tokens working, keep `credentialsRequired: false` for anonymous
routes, and keep socket authentication on the same middleware.

## Feature flow

HTTP request with `Authorization: Bearer <token>` (or the socket `?token=`) →
[`jwtMiddleware`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/JwtMiddleware.kt)
(express-jwt) → `secret` callback `signingSecret(request, token)` chooses the
Coupling signing secret or the Auth0 JWKS key based on `token.payload.iss` →
verified `request.auth` → `ApiGuard` returns 401 when there's no user →
GraphQL.

Where it breaks: express-jwt passes `null` to the `secret` callback when the
token doesn't decode. `signingSecret` reads `token.payload` without a null
check, so a `TypeError` reaches Express's default error handler. That handler
answers 500 and includes the stack. The same middleware backs
[`SocketFlow`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/socket/SocketFlow.kt),
so a malformed socket token probably fails the same way. That isn't verified.

## Starting evidence (2026-12-07)

- `POST /api/graphql` with `Authorization: Bearer invalid-synthetic` returns
  500 on both `sandbox.coupling.zegreatrob.com` and `coupling.zegreatrob.com`.
  The body is an HTML page containing
  `TypeError: Cannot read properties of null (reading 'payload') at signingSecret (…JwtMiddleware…)`.
- The same request with no `Authorization` header returns 401 `Unauthorized`.
- First seen from the JVM CLI during CPL-79's handshake checks, which used
  synthetic invalid credentials.

## Acceptance evidence

- An endpoint test against the local Express stack, the same boundary the SDK
  suites use, sends an undecodable bearer token and expects 401 with no stack
  trace in the body. The test should fail before the fix and pass after it.
  Name the existing test owner when the test is written; see
  [testing](../context/TESTING.md#choosing-a-test-boundary).
- Existing SDK and endpoint suites still pass with valid tokens under
  `./gradlew check`.
- After deployment, the sandbox and production probes above return 401. This
  needs only a read-only request with a synthetic token.

## Plan

1. **401 for an undecodable token.** Handle a missing or undecodable token at
   the middleware boundary that owns the decision, and let express-jwt report
   it as an authentication failure instead of throwing a `TypeError`. Make
   sure that failure reaches a 401 response. Check whether express-jwt's
   `UnauthorizedError` already maps to 401 in this app, and add the smallest
   handler if it doesn't. Verify the status of the local WebSocket upgrade
   with an undecodable query token.
2. **Keep general error handling as follow-up work.** Inspect the deployed
   Lambda configuration for `NODE_ENV`. This card covers authentication
   failures. Sanitizing other unhandled Express errors requires its own work
   card and response contract.
3. **Confirm after deployment.** Record the sandbox and production 401
   probes, then close.

## Execution Log

- 2026-12-11 — The local WebSocket upgrade through Caddy and Express returned
  HTTP 401 with an empty body for an undecodable query token. The socket
  adapter forwards the Express status and emits its own empty rejection.
  AWS Lambda configuration confirms that neither the API nor the WebSocket
  connect function explicitly sets `NODE_ENV` in sandbox or production.
  Keep general unhandled-error response handling as follow-up work. The
  remaining acceptance gate is the sandbox and production HTTP check after
  an authorized deployment of the fix.
- 2026-12-11 — Added `AuthenticationEndpointTest` at the SDK local Express
  boundary: the undecodable token reproduced 500, and then a 401 with a stack
  trace. The shared JWT secret callback now lets verification reject a null
  decode, and the HTTP middleware returns a plain 401 for authentication
  errors. General unhandled-error responses remain outside this slice; deployed
  Lambda `NODE_ENV` and malformed socket behavior still need verification.
  Sandbox and production probes remain pending deployment authorization.
- 2026-12-07 — Opened from the CPL-79 closeout observation of a 500 for an
  invalid CLI token. Read-only probes reproduced it on sandbox and production
  and located the crash in `signingSecret`.
