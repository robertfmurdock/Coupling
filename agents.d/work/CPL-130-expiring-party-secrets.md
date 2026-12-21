# CPL-130 — Let teams set an expiration for a Party Secret

**Work card protocol: 3**

## Time

**Started:** 2026-12-21 11:46 EST (local clock).

**Initial estimate (2026-12-18, low confidence):** 1 day.

Covers optional expiration through issuance, authentication, listing and
the client. Assumes existing JWT expiry validation and revocation can be
reused. The largest uncertainty is the lifetime of connections established
before expiry. Allow for Kotlin compilation and endpoint test waits.
There is little comparable timing evidence.

## Goal and constraints

Let a team authorize a temporary integration until a chosen time without
having to remember to revoke it. Expiration applies independently of access
level. Preserve existing secrets and callers that omit expiration. A
secret with no deadline remains valid until revoked under today's rules.

Keep the deadline fixed at creation. Leave renewal, rotation, automatic
record cleanup and dashboard sign-in outside this card. No dependency on
the read-only work in CPL-129.

## Feature flow

Today [JwtSecretHandler](../../server/secret/src/jsMain/kotlin/com/zegreatrob/coupling/server/secret/JwtSecretHandler.kt)
issues party tokens without an expiry. The two-hour user connection token
has a separate purpose and keeps its current behavior.

1. Party Secrets → SDK `CreateSecretCommand` → GraphQL `createSecret`
   carries an optional expiration instant. The server rejects a deadline
   that has already arrived before saving or issuing anything.
2. Store the deadline with the secret and use the same instant for JWT
   expiration. Return it through `secretList` so the team can see when
   access ends. Agree on time precision across these representations.
3. The server enforces the deadline on authentication. Activity never
   extends it. Existing `deleteSecret` can end access early.

## Acceptance evidence

- With a controlled clock, prove the credential works just before the
  deadline and is denied at and after it. Confirm validation against the
  actual server authentication path. Avoid tests that sleep until expiry.
- Extend [SdkSecretTest](../../sdk/src/commonTest/kotlin/com/zegreatrob/coupling/sdk/SdkSecretTest.kt)
  to verify creation, use, listing with unchanged expiration and early
  revocation. Invalid deadlines leave no secret behind. Check that older
  records and omitted expiration still work.
- Trace any long-lived connections that accept Party Secrets. Establish
  what happens to an already connected client at expiry and ensure it
  cannot continue receiving private updates indefinitely.
- Exercise the client with and without a deadline. Make the time zone
  clear, preserve the chosen instant across a reload and distinguish an
  expired entry from an active one without exposing the token again.

## Plan

1. Add the optional deadline to Party Secrets creation and show expiration
   in the list, including entries created through the SDK. Review the form and list at
   desktop and narrow widths with active, expired and undated entries.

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

## Visual evidence

[Party Secrets before and after](https://github.com/robertfmurdock/Coupling/issues/3545)
