# CPL-140 — Keep Caddy health checks from exhausting Docker process slots

**Work card protocol: 4**

## Time

**Started:** 2027-01-01 09:46 EST (local clock).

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

Docker runs the [Caddy health check](../../docker-compose.yml#L49) every two
seconds. Alpine wget uses an ssl_client helper for HTTPS. After wget exits,
the helper remains a zombie under Caddy (PID 1). A successful HTTP response
makes the service healthy even as unreaped children consume Docker VM process
slots. Eventually Docker cannot spawn probes or start unrelated containers.

## Acceptance evidence

Extend the existing local stack verification to repeat the configured check
in an isolated instance and compare zombie counts before and after the batch.
Count all ssl_client zombies regardless of parent. Allow a short settling
period and assert no growth. The current check only observes wget's exit
status, so it misses this leak. Confirm the normal endpoint still succeeds,
an unavailable upstream still fails the probe and scheduled probes stay
healthy after recovery. A short batch exposes the observed per-probe leak
without deliberately exhausting the host.

## Plan

1. Record and commit the start timestamp before implementation.
2. Reproduce the growth using the configured wget command. Try Compose
   `init: true` on Caddy so an init process adopts and reaps children.
   Recreate the service and verify both probe behavior and child cleanup.
   Deliver the fix and regression check together.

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
