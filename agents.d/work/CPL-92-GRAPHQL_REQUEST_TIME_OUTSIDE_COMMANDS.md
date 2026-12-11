# CPL-92 — Account for API request time spent outside commands

**Work card protocol: 3**

## Time

**Revised remaining-work estimate (2026-12-08; low confidence): 1 day.** This is
a current estimate, not an initial estimate. Assumes local reproduction
identifies an actionable request cost and the existing evidence suffices.
Lambda-only behavior, access, or a decision on new instrumentation can add time
and waiting. CPL-62’s continued investigation spanned about 17 elapsed hours,
but began before that request and is not a full effort measure. The earlier
remaining-work range is preserved in Git history.

See the [timing evidence](../research/work-card-timing-retrospective.md); the
available intervals are not calibrated forecasts.

**Started:** 2026-12-11 approximately 14:30 -0500.

## Goal and constraints

Find out where production API request time goes when commands account for
only a small part of it, and reduce the largest share that Coupling owns.
[CPL-66](../work_completed/CPL-66-APPLICATION_LOG_PERFORMANCE_OBSERVABILITY.md)
made command timing queryable. Its first production trace showed one
`POST /api/graphql` taking 1.75 s, while the commands in that request took
about 240 ms between them. The same trace also dispatched `PartyQuery` nine
times. Preserve GraphQL schema behavior, authorization, and the existing log
contract. Use the
[documented queries](../../Architecture.md#query-server-command-logs) and
existing read-only CloudWatch access. Add timing only at an owning boundary
when the existing request and command records cannot locate the cost.

## Feature flow

```text
Browser / SDK  POST /api/graphql  (X-Request-ID)
  → Express middleware: Tracer, RequestLogger start, JWT, user loading, ApiGuard
  → GraphQL execution over CouplingResolvers
      → Party field resolvers: each scalar field dispatches PartyQuery(entity.id)
          → LoggingActionPipe → CachedPartyRepository.getDetails (per-request cache)
  → RequestLogger end: one record with request duration
```

The request record and command records share a trace ID. The gap between the
request start (end timestamp minus duration) and the first command start
belongs to middleware and GraphQL setup. That stage has no command records
today. The card ends at a measured breakdown and the slices it justifies.
Today's exercisable operation is the Party Configuration load, which uses
`PartyListQuery` plus the per-field `PartyQuery` resolvers.

## Starting evidence (prod API Lambda, 7 days to 2026-12-07)

- **Request vs command time.** 162 `/api/graphql` requests: p50 1,141 ms and
  p95 1,934 ms. Command p95s: `PartyListQuery` 197 ms, `SaveContributionCommand`
  207 ms, `CurrentPairAssignmentDocumentQuery` 281 ms (n=4), `PartyQuery` 16 ms.
- **Pre-command gap.** In trace `4d6904f1-8fda-4992-88e9-f19781a22613`
  (release `1.1.986`), the request began at about 18:28:14.197Z. The first
  command (`PartyListQuery`, 153 ms) started at 18:28:15.705Z, about 1.5 s
  later. The request ended at 18:28:15.945Z. The Lambda sandbox had started
  5 s before, and the invocation was warm.
- **Fixed per-request cost.** Non-GraphQL routes are also slow: `/robots.txt`
  p50 397 ms, `/api/health` p50 496 ms, `/` p50 281 ms, while `/latest-cli`
  has p50 22 ms. Warm invocations had p50 938 ms (n=267). Cold invocations had
  p50 596 ms plus an average 1,324 ms init (n=189). The route mix probably
  differs between the two groups, so this comparison is only a lead.
- **PartyQuery fan-out.** Every `Party` scalar field (`name`, `email`,
  `pairingRule`, and nine others) is a separate `getPartyDetailsResolve`, so one
  party load dispatches a `PartyQuery` per selected field. The Party
  Configuration load dispatched exactly nine in each of the top eight traces.
  `CachedPartyRepository` makes repeats cheap (prod p50 0.09 ms), so the main
  costs are log volume (18 records per load) and per-field dispatch. When the
  cache is cold, concurrent resolvers wait on its mutex. A sandbox trace on
  2026-12-05 showed five `PartyQuery` commands of about 40 ms each, all ending
  within 2 ms of each other.
  [`CouplingResolvers`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/graphql/CouplingResolvers.kt#L122) ·
  [`PartyResolver`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/entity/party/PartyResolver.kt#L11) ·
  [`CachedPartyRepository`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/CachedPartyRepository.kt#L10).

## Acceptance evidence

- A dated breakdown for a representative `/api/graphql` request and for
  `/api/health`. It splits elapsed time into middleware stages, GraphQL
  execution, and commands. Each figure gives its window, sample size, and the
  query or record behind it. Unexplained time is stated as such.
- For each Coupling-owned cost worth reducing, either a linked slice or card
  with an observable target, or a recorded reason to leave it. This includes
  the `PartyQuery` fan-out.
- Any shipped reduction is shown by the same queries over comparable windows
  before and after the release.

## Plan

0. **Record the work start** before investigation.
1. **Locate the fixed per-request cost.** Read the middleware chain and
   startup path for per-request awaits, such as JWT key fetches, secret or
   configuration loads, catalog selection, or socket client construction.
   Reproduce locally with the existing Compose stack and the request log
   where possible. If the cost appears only in Lambda, propose the smallest
   owning-boundary timing record and agree on it with the maintainer before
   adding it.
2. **Decide the PartyQuery fan-out.** Compare resolving `Party` details once
   on the parent node with keeping the per-field resolvers. Weigh log volume,
   cold-cache contention, and GraphQL contract risk. Ship it as its own
   slice only if the comparison justifies it.
3. **Record the breakdown and follow-ups.** Close once each finding has a
   disposition.

## Execution Log

- 2026-12-07 — Opened from the CPL-66 production check. Starting evidence
  gathered with read-only Logs Insights queries against
  `/aws/lambda/coupling-server-prod-api`.
