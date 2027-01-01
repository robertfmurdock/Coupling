# CPL-140 — Keep Caddy health checks from exhausting Docker process slots

**Work card protocol: 4**

## Time

**Started:** 2027-01-01 09:46 EST (local clock).

**Completed:** 2027-01-01 around 10:00 EST on master. About 14 minutes
elapsed and roughly 7 minutes focused, estimated from the local clock,
session activity and Gradle timings. The two-hour estimate allowed for
building an isolated stack. Sharing Express with a disposable Caddy made
that unnecessary. Build and sign-in waits account for most of the gap
between focused and elapsed time.

**Initial estimate (2027-01-01):** 2 hours.

Assumes Compose can supply a reaping init process. Allow time to recreate the
local service and run the existing checks. The main uncertainty is where to
exercise repeated probes without disturbing another developer's stack.

## Goal and constraints

Developers can leave the local Coupling stack running without preventing
other containers or health checks from starting. Preserve the HTTPS route,
readiness semantics and local certificates. Limit the change to local
Compose and its verification. Restarting Caddy clears the backlog temporarily.

## Feature Flow

Docker runs the [Caddy health check](../../docker-compose.yml#L50) every two
seconds. Alpine wget uses an ssl_client helper for HTTPS. When Caddy ran
as PID 1, those helpers accumulated as zombies even while probes succeeded.
They could consume every process slot in the Docker VM. Compose now starts
Docker's init process as PID 1 to adopt and reap the helpers.

## Acceptance evidence

Extend the existing local stack verification to repeat the configured check
in an isolated instance and compare zombie counts before and after the batch.
Count all ssl_client zombies regardless of parent. Allow a short settling
period and assert no growth. Exit status alone misses this leak.
Confirm the normal endpoint still succeeds, an unavailable upstream
still fails the probe and scheduled probes stay healthy after recovery.
A short batch exposes the observed per-probe leak
without deliberately exhausting the host.

## Outcome

Local Caddy now reaps health check helpers. Existing containers pick up
the fix on recreation. The HTTPS command, interval, retries, routing and
developer CA are unchanged.

## Execution Log

- 2027-01-01 — During TestMints release verification, Docker reported
  49,766 tasks for coupling-root-caddy-1 while docker top showed Caddy
  with 30 live threads. Docker could no longer spawn containers and health
  probes failed with “Resource temporarily unavailable”. Restarting only
  Caddy restored container creation. The original tasks could not be
  individually inspected while Docker was exhausted.
- After restart, `docker exec coupling-root-caddy-1 ps -o pid,ppid,stat,comm`
  showed ssl_client children in state Z with PPID 1. Three consecutive
  successful runs of `wget --no-check-certificate -q -O /dev/null https://localhost/api/health`
  inside Caddy raised the count from 11 to 12, 13 and 14. At the configured
  interval that can add about 43,000 zombies per day. No Compose fix applied.
- Controlled probe on the same image and network, using a sleeping process
  in two disposable containers and running wget via docker exec. After 20
  successful checks and a one-second settling period, the container without
  init had 20 ssl_client zombies. With Docker's `--init` it had zero.
  This supports trying Compose `init: true`. It does not verify Caddy
  startup, shutdown or readiness with the actual Compose change.
- 2027-01-01 — Extended [localExpressSmoke](../../build.gradle.kts) for
  SDK, E2E and server startup. Compose runs a disposable Caddy on the
  existing Express network without published ports and with anonymous
  data and config volumes. Docker inspect supplies the configured command.
  With five explicit probes plus scheduled checks, the count of all
  ssl_client zombies rose from 1 to 7 before the fix and stayed at 0
  with [init enabled](../../docker-compose.yml#L34). The task stops the
  disposable container in a finally block. A warm smoke and link check
  took about four seconds including Gradle startup.
- Disconnecting only a disposable Caddy from the network produced HTTP 502
  and nonzero scheduled exits. The outage stayed below the unhealthy
  threshold. After reconnecting, four successive scheduled probes succeeded.
  Recreated only the checkout's Caddy. Docker showed docker-init as PID 1,
  no zombies and five successful scheduled probes. The original CA and
  Express header check passed with `:localExpressSmoke -x :composeUp`.
- Full verification blocked at `:composeUp` reading the Stripe public key
  from SSM. AWS STS confirmed expired SSO. The focused check used the
  running Express service and did not exercise credential loading.
- Renewing the session restored the normal Compose startup path.

## Closeout Review

The [root smoke task](../../build.gradle.kts#L136) runs after Compose
startup for server development and integration tests. Its existing curl
check verifies the local CA and Express header. The added task action
waits for a healthy disposable copy of the [Caddy service](../../docker-compose.yml#L33),
runs its configured probe five times and gives helpers a second to exit.
It counts every ssl_client zombie regardless of parent and fails on
growth. The outage and recovery exercise remains manual so routine checks
never interrupt the upstream.

The whole-change design, Gradle and test reviews kept the existing task
and its project name provider. The live check runs at execution time even
with configuration cache reuse. Only the local container process tree
changes. Application behavior is unchanged in both feature flag states.

## Retro

The short batch caught a leak that a green health status concealed.
Using the real service in a disposable container was worth the few seconds
it added. It also let us test failure and recovery without stopping Express.
The check covers the observed per-probe leak. It cannot rule out slower
leaks or identify every task present during the original exhaustion.
