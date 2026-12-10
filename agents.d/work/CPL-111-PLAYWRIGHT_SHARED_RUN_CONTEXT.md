# CPL-111 — Reuse one signed-in Playwright context across the run

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 2 hours. One slice in the
Playwright harness. The main uncertainties are whether listeners clean up
reliably between tests on a reused page, and whether tracing behaves the same
when it starts and stops repeatedly on one context. CPL-104's two slices took
about 1 hour 20 minutes of focused time with similar E2E run waits, so it is a
weak comparison.

**Started:** 2026-12-10 13:43 EST.

## Goal and constraints

Shared E2E cases on Playwright take about twice as long as on WDIO. Timing
the phases on 2026-12-10 showed where the extra time goes:
- About 350ms creates a new context.
- About 800ms loads the app cold at `/` and waits for the Party List.
- Seeding Auth0 takes about 30ms, so saved storage state would not help.

Every `withAuthenticatedPage` call pays both of the first two costs. WDIO
keeps one browser session for the whole run.

The owner accepts browser state shared across tests, because the important
state is on the server and tests already scope it with disposable parties.
Constraints:
- Sign in and run the Auth0 leak check once per run, in the fresh context.
- Keep the per-test browser log policy, dialog handling and sanitized failure
  traces.
- Each test must start from a clean page, with no earlier test's listeners
  and no page activity left over from it.
- Harness tests that need a fresh context, such as the trace and log policy
  tests, keep using `withPlaywrightPage` directly.

## Feature Flow

A contributor runs `./gradlew :e2e:playwrightRun`. The first
`withAuthenticatedPage` opens one JSMints page and keeps it open until
Mocha's `after` hook. That first call checks that the context starts
without an Auth0 cache, seeds it and waits for the Party List. After that,
each test registers its log and dialog listeners, records a trace, runs, and
then removes its listeners and sends the page to `about:blank`.

## Plan and acceptance evidence

1. Hold the run's page open, reuse it in `withAuthenticatedPage`, and add
   listener cleanup. All Playwright cases pass. Compare the
   `jsNodePlaywrightTest` wall time with the 37.1s baseline taken with
   `--rerun --profile` on 2026-12-10, and record both.
2. Show that isolation still holds:
   - A deliberate warning in one test must not fail the next one.
   - A deliberate failure must still produce a sanitized trace.

## Execution Log
