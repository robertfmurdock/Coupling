# CPL-130 — Let teams set an expiration for a Party Secret

**Work card protocol: 4**

## Time

**Started:** 2026-12-21 11:46 EST (local clock).

**Initial estimate (2026-12-18, low confidence):** 1 day.

Covers optional expiration through issuance, authentication, listing and
the client. Assumes existing JWT expiry validation and revocation can be
reused. The largest uncertainty is the lifetime of connections established
before expiry. Allow for Kotlin compilation and endpoint test waits.
There is little comparable timing evidence.

**Initial completion:** approximately 2026-12-21 12:11 EST on master. About 25 minutes
elapsed and 15–20 minutes focused, from the local clock, session and Git
history. Build and browser waits account for most uncertainty. The original
estimate allowed for more socket work. Both transports share a recipient
lookup and the existing visual fixture covered the page.

**Promotion:** 2026-12-21 approximately 12:12–12:15 EST on master.
About 30 minutes total elapsed and 17–22 minutes focused including
promotion, based on the local clock and session.

## Goal and constraints

Let a team authorize a temporary integration until a chosen time without
having to remember to revoke it. Expiration applies independently of access
level. Preserve existing secrets and callers that omit expiration. A
secret with no deadline remains valid until revoked under today's rules.

Keep the deadline fixed at creation. Leave renewal, rotation, automatic
record cleanup and dashboard sign-in outside this card. No dependency on
the read-only work in CPL-129.

## Feature flow

[Party Secrets](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/party/PartySecretsPage.kt)
offers expiration with either flag setting. [CreateSecretPanel](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/party/CreateSecretPanel.kt)
reads a UTC minute or leaves the deadline empty. The confirmation and list
show the saved deadline and whether it has passed.

The [SDK](../../sdk/src/commonMain/kotlin/com/zegreatrob/coupling/sdk/SdkCreateSecretCommandDispatcher.kt)
passes the optional instant through [createSecret](../../server/src/jsMain/resources/schema.graphqls).
The [command](../../server/actionz/src/jsMain/kotlin/com/zegreatrob/coupling/server/action/ServerCreateSecretCommandDispatcher.kt)
validates once before saving to [DynamoDB](../../libraries/repository/dynamo/src/jsMain/kotlin/com/zegreatrob/coupling/repository/dynamo/DynamoSecretJsonMapping.kt)
and issuing through [JwtSecretHandler](../../server/secret/src/jsMain/kotlin/com/zegreatrob/coupling/server/secret/JwtSecretHandler.kt).
User connection tokens keep their two-hour duration. The creation result
and secret list carry the same deadline. Only creation returns a token.
[SocketFlow](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/socket/SocketFlow.kt)
passes the signed secret ID to connection storage.
[Connection lookup](../../server/actionz/src/jsMain/kotlin/com/zegreatrob/coupling/server/action/connection/CouplingConnectionGetSyntax.kt)
checks the party's secrets only when there are secret-backed connections.

## Closeout review

- [Panel tests](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/party/CreateSecretPanelTest.kt)
  cover standard rendering, blank and invalid input, the dispatched UTC instant
  and expired, active and undated labels. Modern Web Guidance informed the
  native field, explicit zone and validation after interaction. Design review
  kept the deadline under the ID to preserve table width.
- [SdkSecretTest](../../sdk/src/commonTest/kotlin/com/zegreatrob/coupling/sdk/SdkSecretTest.kt)
  exercises GraphQL issuance, use, fixed precision, listing, rejection and
  early deletion. [Action tests](../../server/actionz/src/jsTest/kotlin/com/zegreatrob/coupling/server/action/CreateSecretCommandTest.kt)
  check the signer and store stay untouched on rejection.
- [Express authentication](../../server/src/jsTest/kotlin/com/zegreatrob/coupling/server/express/route/PartySecretAuthenticationTest.kt)
  checks a real signed token one millisecond before, at and after expiry.
  [Connection tests](../../server/actionz/src/jsTest/kotlin/com/zegreatrob/coupling/server/action/SecretConnectionTest.kt)
  advance time across expiry with another viewer still present. TestMints
  and production review checked sender and recipient access separately.
  This covers the action boundary, without holding a live transport open.

## Execution Log

- 2026-12-18 — Planned fixed expiration for temporary access. A team can
  set an end time even when nobody will be available to revoke the secret.
- 2026-12-21 — The server rounds optional `expiresAt` down to whole JWT
  seconds before validating, saving and signing. Omitted and legacy values
  have no deadline. Express checks the signed deadline on HTTP and socket
  handshakes. Full-access sockets now store the secret ID. Each recipient
  lookup checks active records when a secret is present. Expired or revoked
  connections can remain open but lose broadcasts, initial state and incoming
  updates. Disconnect still removes the record. Read-only sockets remain
  unsupported. Existing connections without a secret ID keep prior behavior.
- 2026-12-21 — Added the prerelease field and shared status display to the
  confirmation and list. The browser fixture loads an SDK-created deadline.
- 2026-12-21 — RoB approved promotion after the prerelease review. Removed
  the flag from the Party Secrets page and its components. The approved
  layout now applies with prerelease features disabled as well.

## Visual evidence

[Party Secrets before and after](https://github.com/robertfmurdock/Coupling/issues/3545)
compares 1280 × 1100 and 820 × 1100 captures. Generated IDs differ. The existing
header overflows at the narrower width. The expired label was reviewed
in component tests.

## Retro

Rechecking the secret when loading viewers covers early revocation and
expiry together. It costs a secret-list read on broadcasts with integration
viewers. That seems worth the simpler authorization path. The most useful
check was keeping a regular viewer in the expiry test, since dropping all
viewers would otherwise look like successful enforcement.
