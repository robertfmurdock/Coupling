# CPL-128 — Explore a Coupling current-pairs panel for ze-great-dashboard

**Work card protocol: 3**

## Time

**Started:** 2026-12-18 12:20 EST (local clock).

**Initial estimate (2026-12-18, low confidence):** 4 hours.

Covers contract review, a focused local browser experiment and a recommendation.
Assumes both checkouts and a test party are available. Local startup and sign-in
are the likely waits. The largest unknown is authorization inside the dashboard
frame. There is little comparable timing evidence.

Completed on master around 12:26 EST on 2026-12-18 by the local clock.
Elapsed about six minutes, roughly five focused. Local services were readily
available and the preflight failure settled feasibility before sign-in or
party setup, shortening the investigation considerably.

## Goal and constraints

Decide how a team could see who is paired together on a shared dashboard and
see the next rotation without reloading the board. Explore a Coupling-owned,
read-only client that consumes Coupling GraphQL through the dashboard's
incubating whole-panel widget contract. End with a recommendation and the
smallest useful follow-up. Keep experiments temporary and leave both products
unchanged.

## Feature flow

Today the [current pairs page](../../client/src/commonMain/graphql/queries.graphql)
uses `currentPairsPageQuery`. The initial candidate selected only snapshot names. The shared
[fragment](../../sdk/src/commonMain/graphql/fragments.graphql) also requests
emails and other details a shared display should omit.

```graphql
query DashboardPairs($partyId: PartyId!) {
  party(input: { partyId: $partyId }) {
    currentPairingSet { pairs { players { name } } }
  }
}
```

Recommended flow for a future implementation

```text
Party member grants display access → dashboard server stores grant privately
Board poll → server asks Coupling for this grant's current groups
           → one timestamped reading drives host status and widget data/onData
           → frame displays names until superseded, withdrawn or expired
```

## Acceptance evidence

- Show how a board operator would configure the panel, what viewers can see,
  and who grants and revokes access. Trace the credential lifetime and party
  boundary. Keep secrets out of public config and the published module.
- Record a sanitized observation from a real sandboxed board using test data,
  or the specific contract constraint that prevents the attempt. Check the
  declared `connect` origins, CORS for an opaque origin (`null`) and behavior
  without third-party cookies. A standalone preview cannot establish access.
- Compare direct GraphQL access with a host-supplied reading against the same
  criteria of party privacy, freshness and changes required in each repository.
  Recommend a path or explain the smallest missing capability. Distinguish
  observed results from proposed behavior for a rotation, no current set,
  a failed refresh and revoked access. Make clear when names disappear so
  obsolete pairs cannot look current.

## Outcome

**Use a host-supplied reading.** A board operator cannot safely configure a
private current-pairs widget with today's contract. The server needs a way
to read only the selected party's current groups. Keep the Coupling-owned
renderer small and give it no Coupling credential.

| Approach | Party privacy | Freshness | Required work |
| --- | --- | --- | --- |
| Direct GraphQL | Public config and published code cannot hold a bearer. An opaque origin cannot identify an approved board. | Widget needs independent polling or an authenticated socket. A green host health check can coexist with a failed read. | Coupling would need a scoped sign-in, renewal and cross-origin API flow. Dashboard would need a way to bootstrap that flow in the sandbox and report its status. |
| Host reading | Server holds a revocable grant. All board viewers, nearby people and pinned code can still see names. | Stamp each successful source read, including unchanged groups. Host and widget share its outcome. | Coupling supplies the narrow read below. Dashboard adds a credentialed server adapter, a grouped signal and expiry handling. The existing scalar HTTP and pipeline signals cannot carry typed groups. |

**First slice in Coupling.** Add a dedicated read-only display grant and
a fixed current-groups read. Bind the party at issuance and derive it from
the grant on every read. Test that another party cannot be selected, the
grant cannot authorize general GraphQL or writes, and deletion and expiry
deny the next read. Include a renamed player, a missing roster entry and
an empty set. This can ship independently of a dashboard renderer.

**Proposed operation.** An authorized party member issues an expiring grant
for one board, transfers it once to the operator's server secret store and
can revoke it in Coupling. Require explicit replacement before expiry.
The operator restricts board access to the approved audience, enables
prerelease widgets, selects the server source by reference, pins the module
and its reviewed policy by URL and SHA-256 and leaves `connect` empty.
Keep credentials out of URLs, logs, envelopes and config. Review the module
origin too, since the frame can still contact it. Send only ordered groups
of display names, observation time and status. Omit IDs, emails, unpaired
players, source links containing private details and raw errors.

**Proposed viewer behavior**, using a 30-second poll and a 60-second maximum
age as starting values. No live party data was fetched.

- On rotation replace all groups on the next successful poll without a
  board reload. Ignore older responses. Show when the source was checked.
- For an authorized party with no current set or no groups, clear names
  and show “No current pairs”. A missing party or partial GraphQL error
  is a failed read.
- Clear names on a reported failure or denial and show “Unavailable” or
  “Access revoked” as appropriate. Stop using a denied grant. Revocation
  takes effect at the source on the next read, not instantly on screen.
- If delivery stops, expire names independently of callbacks at 60 seconds
  from the last successful observation. Check age on mount and resume too.
  The host should hide an expired frame even if the module stalls. A
  suspended browser cannot guarantee timely erasure. Restore names only
  from a fresh authorized reading.

## Execution Log

- 2026-12-18 — The dashboard's `docs/remote-panels-initiative.md` names Coupling
  as a whole-panel example and leaves sign-in to the widget author. Start with
  access feasibility before investing in presentation.
- 2026-12-18 — Recorded the start in e22c85e3a. Compared the existing page
  and party credentials with dashboard 2b6bd37. Exercised two temporary
  panels against local Coupling in Chrome 159. The independent successful
  host reading masked both fetch failures. Chose a server reading and
  left both products unchanged.

## Closeout review

Can a board show private pairs today? The evidence below follows the
existing components from the screen to the data. Only this card is
retained. The probe introduced no production code or permanent fixture.

1. **Board and frame.** Used the sibling's Vite client and Node server,
   `ENABLE_PRERELEASE_FEATURES=true`, and two copies of the scalar panel
   from `boards/remote.yaml` with the prerelease schema modeline. A loopback
   JSON fixture supplied `$.version`. Playwright served a hash-pinned test
   module and the example policy at the example URLs. Both real `/widget/v2`
   frames reported origin `null`, host state `ok` and fetch `TypeError`.
   Both host panels displayed “Value read” and “Unverified widget data”.
2. **Network control.** Each module attempted the query above with a dummy
   party ID, invalid test bearer, JSON POST and `credentials: "omit"` to
   `https://localhost/api/graphql`. With no extra origins Chrome reported
   `connect-src blob: https://widgets.example.org` blocking the request.
   Adding `https://localhost` exposed a CORS failure for origin `null`.
   A matching OPTIONS request with requested method POST and headers
   authorization and content-type returned 401 without Allow-Origin.
   This prevented a browser read before a real credential was needed.
   These observations cover local Caddy and Express only.
3. **Host authority.** Local `GET /api/health` returned 200 and plain
   `OK`. [healthRoute](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/IndexRoute.kt)
   initializes a dispatcher. It could serve as a scalar service check but
   proves nothing about party access or rotations. The sibling's
   `docs/widget-author.md` describes public config, no token or popup helper,
   and retention of a confirmed reading when updates fail. A callback
   alone cannot act as an expiry timer.
4. **Authorization.** Existing create and delete secret resolvers require
   an authorized party dispatcher.
   [JwtSecretHandler](../../server/secret/src/jsMain/kotlin/com/zegreatrob/coupling/server/secret/JwtSecretHandler.kt)
   signs a party subject and secret ID without an expiry. The two-hour
   token is for user connection.
   [UserLoadingMiddleware](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/UserLoadingMiddleware.kt)
   requires a successful use record and constructs a user authorized for
   that party. [DynamoSecretRepository](../../libraries/repository/dynamo/src/jsMain/kotlin/com/zegreatrob/coupling/repository/dynamo/secret/DynamoSecretRepository.kt)
   looks up the secret before recording use, so a missing secret fails.
   This grants general party access beyond the display query.
5. **Display semantics.** GraphQL.js validated the original selection and
   a variant adding `playerList { id name }` and snapshot player IDs against
   the [schema](../../server/src/jsMain/resources/schema.graphqls).
   [PairAssignments](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/pairassignments/PairAssignments.kt)
   overlays roster entries by ID, falling back to the snapshot. Names alone
   can therefore show an old name. Do the join inside Coupling and preserve
   group boundaries and sizes. [SocketedPairAssignments](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/pairassignments/SocketedPairAssignments.kt)
   uses an Auth0 access token and replaces assignments on adjustment messages.
   The board cannot assume that page session.

Whole-change review checked the evidence against the source, separated
local failures from proposed behavior and simplified the follow-up to one
read boundary. No product, build or UI changes require migration.
