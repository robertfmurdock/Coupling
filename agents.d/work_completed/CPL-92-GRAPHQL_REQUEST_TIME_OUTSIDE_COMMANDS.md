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

**Completed:** 2026-12-11 approximately 15:20 -0500, integrated on `master`
with the closeout commit. **Elapsed:** about 50 minutes, including about
14 minutes between work sessions and the release wait. **Focused:** roughly
25–35 minutes; the session record does not establish exact active time.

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
      → secret authentication: record use of an active secret (one list read)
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

## Outcome

Secret authentication no longer reads the same history twice, and independent
legacy repository checks overlap during catalog initialization. Production
examples below show both changes in the logs; their sample sizes do not establish
a latency distribution. The growing secret-history read belongs to the
[DynamoDB schema proposal](../../DYNAMODB_SCHEMA_PROPOSAL.md). The maintainer
accepted the remaining unattributed middleware and GraphQL time without adding
stage timing.

## Closeout Review

- **Question → evidence → disposition:** Request and command records, with
  existing Dynamo timing, identify the secret-history and table-check costs;
  the dated traces and their unexplained portions are in the execution log.
  The repeated Party field dispatches are retained for the recorded reason.
- **Caller → middleware → repository:**
  [`userFromSecret`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/UserLoadingMiddleware.kt)
  consumes the active-secret decision from the changed
  [`DynamoSecretRepository`](../../libraries/repository/dynamo/src/jsMain/kotlin/com/zegreatrob/coupling/repository/dynamo/secret/DynamoSecretRepository.kt).
  [`SdkSecretTest`](../../sdk/src/commonTest/kotlin/com/zegreatrob/coupling/sdk/SdkSecretTest.kt)
  covers token use, timestamp updates and revocation; the
  [`DynamoSecretRepositoryTest`](../../libraries/repository/dynamo/src/jsTest/kotlin/com/zegreatrob/coupling/repository/dynamo/secret/DynamoSecretRepositoryTest.kt)
  covers active, deleted and missing secrets. The existing put helper can
  suppress write failures, so success does not prove the timestamp persisted.
- **Caller → catalog → repositories:** health and API dispatcher construction
  use the changed [`DynamoRepositoryCatalog`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/DynamoRepositoryCatalog.kt).
  Existing server, SDK and end-to-end checks cover assembled behavior; the
  cold production traces below show the checks overlapping. Fresh AWS table
  creation was not independently exercised by this change.
- **Whole-change review:** Reviewed the complete card diff for production
  ownership and simplicity against architecture and code style, and reviewed
  the changed and existing tests against Testing and Testmints guidance. No
  further in-scope refactor was identified. The full `./gradlew check` passed
  for the implementation slices and evidence updates. The release step for
  concurrent initialization succeeded and the production health request
  returned 200; the overall workflow was still running at closeout review.

## Execution Log

- 2026-12-07 — Opened from the CPL-66 production check. Starting evidence
  gathered with read-only Logs Insights queries against
  `/aws/lambda/coupling-server-prod-api`.
- 2026-12-11 — Queried the same log group over 2026-12-04 19:31 to
  2026-12-11 19:31 UTC. In one successful GraphQL request at 16:29:54 UTC
  (trace `6c42a2a6-462f-4413-9f02-dba16709c081`), the request took 1,842 ms;
  its first command started approximately 1,568 ms after request start and
  `PartyListQuery` took 138 ms. Two sequential `DynamoLogger` `itemList`
  operations before the command took 578 and 337 ms. Nine subsequent
  `PartyQuery` calls were individually below 1 ms. A second successful request
  (trace `a0f2b7ff-96b3-406f-b896-b3951c826780`) took 780 ms, with two
  pre-command `itemList` operations of 261 ms each and a 153 ms command.
  These are two examples, not population estimates; concurrent command times
  cannot be summed as elapsed time. Reproduce by filtering `@message` for the
  trace's Lambda request ID (`b8c424bf-cc66-4be4-8d01-da54a8aa4011` or
  `75e450a9-13d9-4bc7-8f07-ec3081b14c71`) and sorting by `@timestamp`.
- The code path for secret-authenticated requests reads all party secret records
  to check revocation, then reads them again to update last-used time. Each use
  writes another historical record, so that query can grow with traffic. The
  trace alone does not identify all remaining middleware time or prove which
  costs dominate other authentication paths. The migration ledger is also read
  during catalog selection; do not cache it without preserving cutover safety.
  A local Compose health request returned 200 in 10.7 ms (one curl sample);
  it does not reproduce production latency. Five health request records appeared
  in the seven-day window above; one on 2026-12-07 at 21:21:10 UTC took
  81.8 ms, with no command records in its
  invocation (`05aab7cf-a07f-4429-93d0-ca2306462f6a`). Health constructs a
  dispatcher but bypasses user loading and GraphQL. Its individual stage times
  remain unexplained. These findings identify an actionable cost without new
  production instrumentation; the required full breakdown remains open.
- 2026-12-11 — Secret authentication now uses the result of recording secret
  use as its authorization decision, removing the preceding duplicate list
  read. The repository returns false for a deleted or missing secret and true
  after attempting to update an active secret. The existing Dynamo put helper
  logs and suppresses write errors, so true does not prove persistence. The
  history scan and production comparison remain open; no latency reduction is
  claimed before release measurement.
- 2026-12-11 — In the 2026-12-05 14:33:55 UTC cold health request (one of
  five health records in the seven-day window above), the request duration was
  357.9 ms. Filtering the same log group by Lambda request ID
  `b2d18623-cd33-4c57-83f6-b7721f056be0` shows ten sequential
  `ensureTableExists` intervals totaling about 165 ms. These checks are inside
  dispatcher construction; their nested `checkTableExists` intervals must not
  be added again. Approximately 193 ms remains outside those intervals and is
  not attributed to individual middleware or dispatcher stages. There are no
  GraphQL or command intervals on this route. Lambda initialization was a
  separate 1,388 ms and is outside the request duration.
- 2026-12-11 — Keep the Party field resolvers for now. `PartyListQuery`
  loads the party records and primes the per-request cache; the nine repeated
  queries in the example above were each below 1 ms, although they produce
  18 command records. Carrying details on every parent node would require
  handling both the list and separately authorized `party` entry points and
  could add work for selections that do not request details. The measured
  request cost does not justify that contract change yet; revisit if log volume
  or cold-cache latency becomes an observed problem.
- 2026-12-11 — Initialize the legacy catalog's independent repositories
  concurrently, waiting for all before returning it. `PLAYER` and `USER` stay
  sequential because both create secondary indexes and DynamoDB requires such
  table creations to be sequential. The cold-request benefit remains to be
  measured after release.
- 2026-12-11 — Moved the remaining secret-history cost to the DynamoDB schema
  rework. The target current secret item supports a direct authentication lookup;
  the migration must preserve revocation and last-use behavior. Do not build a
  separate legacy-history optimization under this card.
- 2026-12-11 — The [release workflow](https://github.com/robertfmurdock/Coupling/actions/runs/48861382291)
  for the duplicate-read reduction succeeded; the production Lambda was last
  modified at 19:56:43 UTC. Querying the same request and Dynamo records in
  two-minute windows 19:37–19:39 and 19:57–19:59 UTC produced two successful
  GraphQL requests in each window. The first window's Party Configuration and
  contribution requests took 1,998 and 878 ms, with two pre-command
  `itemList` reads each (586 + 303 ms and 328 + 237 ms). The second window's
  corresponding requests took 1,373 and 818 ms, with one such read each
  (633 and 592 ms). Filter the API Lambda log group by request IDs
  `85971744-24e7-46f0-87eb-f35d88b1dc55`,
  `c4542d93-1122-4983-abc3-f7fd1af4620e`,
  `dcc8373b-1d5d-4241-beb2-74411252467a`, and
  `35ffc84d-918a-4b33-8ed9-9f23e4afcc1b` for the records. These four
  examples confirm one read was removed, but are too few to estimate a
  reliable latency change; request conditions and individual read times vary.
- In the post-release Party Configuration request, the request lasted
  1,373 ms. Its first command began approximately 1,080 ms after request
  start; one secret-history read within that interval took 633 ms and the
  subsequent catalog's nine logged table checks totaled about 102 ms. The
  `PartyListQuery` itself took 145 ms; GraphQL execution and the remaining
  middleware time cannot be separated with these records. The concurrent
  catalog-initialization slice was still local at this observation.
- 2026-12-11 — Before deploying concurrent catalog initialization, a direct
  `GET /api/health` at 20:10:31 UTC returned 200. Its request log recorded
  538.8 ms, including ten sequential `ensureTableExists` intervals totaling
  approximately 263.6 ms; the checks ran from 20:10:31.562 to 20:10:31.845
  UTC. Lambda reported 1,471.9 ms initialization separately. The client
  observed 3.07 s including network and initialization. These are one cold
  invocation, not a latency distribution. Query the API Lambda log group for
  request ID `f971ca89-a4eb-43dc-a3d6-afb5c2600af2` to reproduce the records.
- 2026-12-11 — After the Lambda update at 20:16:18 UTC, the same direct health
  request returned 200. In one cold invocation at 20:16:47 UTC, the request
  took 497.3 ms; the ten checks overlapped from 20:16:46.810 to 20:16:46.983
  UTC, a 173 ms wall-clock span. The preceding cold sample's corresponding
  span was 283 ms and request duration was 538.8 ms. Lambda initialization
  was separately 1,457.2 ms, and the client observed 2.92 s. Filter the same
  log group by request ID `cd5b4794-b5bc-48b3-8200-a2743b5be1d0` for the
  records. These two samples show overlap and the observed timings, not a
  reliable estimate of the latency distribution; several individual checks
  took longer in the concurrent sample. The Build + Release step of
  [the workflow](https://github.com/robertfmurdock/Coupling/actions/runs/48865838839)
  succeeded at 20:16:58 UTC.
- 2026-12-11 — The maintainer accepted the documented unexplained middleware
  and GraphQL time and chose closeout without additional stage instrumentation.
