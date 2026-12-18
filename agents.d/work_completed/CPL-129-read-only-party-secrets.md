# CPL-129 — Give integrations read-only Party Secrets

**Work card protocol: 3**

## Time

**Started:** 2026-12-18 14:44 EST.
**Completed:** 2026-12-18 about 15:00 EST, after local master integration
and attachment verification, from session timestamps.
**Elapsed:** about 16 minutes.
**Focused:** roughly 10 minutes including the credential-path review,
excluding unattended build and approval waits. The existing GraphQL schema
and disposable party fixture kept the change smaller than estimated.

**Initial estimate (2026-12-18, low confidence):** 3 days.

Includes enforcement, SDK and Party Secrets UI. Assumes the existing party
boundary can be reused. The largest uncertainty is how many authenticated
paths can trigger changes outside ordinary party mutations. Expect waits
for Kotlin builds and endpoint tests. [CPL-47](../work_completed/CPL-47-SECURITY_CRITICAL_HIGH_REMEDIATION.md)
covers related authorization tests but gives little comparable timing data.

## Goal and constraints

Let a team give a reporting tool access to one party without letting it
change the party or delegate access. Offer two choices, full and read-only.
Keep existing secrets and callers that omit the choice working as today.
Preserve who can manage secrets and how human users gain access.

Read-only retains the existing party read surface, which can include emails
and history. Explain that scope when creating a secret. The display example
in [CPL-128](../work_completed/CPL-128-current-pairs-dashboard-panel.md)
inspired this work. Sharing a subset of fields would need a separate use
case. Leave dashboard integration and human roles out of scope.

## Feature flow

Client → SDK → GraphQL → Command → Repository

1. The extended [CreateSecretPanel](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/party/CreateSecretPanel.kt) dispatches
   the choice and displays the returned level next to the one-time value.
   [SecretView](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/party/SecretView.kt) uses the saved level on reload.
2. [SdkCreateSecretCommandDispatcher](../../sdk/src/commonMain/kotlin/com/zegreatrob/coupling/sdk/SdkCreateSecretCommandDispatcher.kt)
   maps the flag into the optional input. The existing PartySecret fragment
   and creation result now carry it back.
3. [CreateSecretResolver](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/entity/secret/CreateSecretResolver.kt) defaults omitted
   input to full. [ServerCreateSecretCommandDispatcher](../../server/actionz/src/jsMain/kotlin/com/zegreatrob/coupling/server/action/ServerCreateSecretCommandDispatcher.kt)
   passes the same secret to [Dynamo storage](../../libraries/repository/dynamo/src/jsMain/kotlin/com/zegreatrob/coupling/repository/dynamo/DynamoSecretJsonMapping.kt)
   and [JWT issuance](../../server/secret/src/jsMain/kotlin/com/zegreatrob/coupling/server/secret/JwtSecretHandler.kt).
4. On use, [JWT middleware](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/JwtMiddleware.kt) accepts the additional
   signed audience only for HTTP. [User loading](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/UserLoadingMiddleware.kt)
   checks the active ID and records use. [GraphQL routing](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/ConfigureRoutes.kt)
   selects a new query-only handler. The existing party checks and player
   lookup skip email grants for restricted identities. Revocation uses the
   existing delete command.

## Closeout review

A team can give a reporting tool current pairs without giving it write access.

- Client — [Selecting Read-only](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/party/CreateSecretPanelTest.kt#L49)
  sends the choice. [Saved rows](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/party/CreateSecretPanelTest.kt#L64)
  distinguish the two credentials.
- SDK → GraphQL — [Current pairs](../../sdk/src/commonTest/kotlin/com/zegreatrob/coupling/sdk/SdkSecretTest.kt#L70)
  reads the saved pairing set and observes last use without losing the restriction.
  [Two aliased mutations](../../sdk/src/commonTest/kotlin/com/zegreatrob/coupling/sdk/SdkSecretTest.kt#L125)
  return errors without another credential. Player saves and deletion leave
  data unchanged. [Socket rejection](../../sdk/src/commonTest/kotlin/com/zegreatrob/coupling/sdk/WebsocketTest.kt#L156)
  leaves the owner alone in presence.
- Command → Repository — [Issuance](../../server/actionz/src/jsTest/kotlin/com/zegreatrob/coupling/server/action/CreateSecretCommandTest.kt#L20)
  saves the same restricted secret it signs. [Older records](../../libraries/repository/dynamo/src/jsTest/kotlin/com/zegreatrob/coupling/repository/dynamo/secret/DynamoSecretRepositoryTest.kt#L31)
  retain full access. [Normal audience validation](../../server/secret/src/jsTest/kotlin/com/zegreatrob/coupling/server/secret/JwtSecretHandlerTest.kt#L30)
  rejects the restricted token.

Whole-change review covered Testmints scenarios, authorization boundaries,
SDK mappings, Kotlin style and Modern Web Guidance for native radio groups.
The access confirmation uses the issued level so changing the form for the
next credential cannot relabel the previous one. Human roles, field-level
filtering and dashboard integration remain outside this card.

## Execution Log

- 2026-12-18 — Planned independently of dashboard authentication. Limit
  the choice to whether the integration can write.
- 2026-12-18 — Added optional `readOnly` to creation and returned it on
  creation and listing. Missing input and legacy records mean full access.
  The JWT audience binds the restriction at issuance. Only HTTP accepts the
  additional audience. Older servers, both socket token paths and user-link
  validation reject it. HTTP still checks the active record and records use.
  The restricted GraphQL schema omits the mutation root, including prerelease
  and non-party commands. Slack uses independent signature verification.
- Endpoint investigation exposed a second party when its player email
  matched the secret ID. Restricted identities now skip email-based grants
  in direct and list queries. The SDK also reports a denied player save
  instead of always reporting success.
- 2026-12-18 — Extended the Party Secrets panel and table with access
  choices, scope guidance and a confirmation tied to the returned secret.
  Added the `party-secrets` capture fixture using two credentials on a
  disposable party. The page is loaded fresh without displaying tokens.

## Visual evidence

[Before and after in #3541](https://github.com/robertfmurdock/Coupling/issues/3541)
show the same fixture at a measured 1280 × 1000 viewport and image size.
Generated secret IDs differ between runs.
