# CPL-129 — Give integrations read-only Party Secrets

**Work card protocol: 3**

## Time

**Started:** 2026-12-18 14:44 EST.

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

Today [user loading](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/UserLoadingMiddleware.kt)
records secret use and constructs a user authorized for one party. That
identity can reach the same party commands as an authorized human.

1. Party Secrets → SDK `CreateSecretCommand` → GraphQL `createSecret` →
   server saves the access choice with the party secret and issues the
   credential. Return the choice in `secretList` alongside its description.
2. Integration presents the token → server validates the active secret and
   retains its access level through authorization → party queries succeed
   and writes are denied before execution. Keep last-used bookkeeping.
3. An authorized manager can still revoke the secret with `deleteSecret`.

## Acceptance evidence

- Extend [SdkSecretTest](../../sdk/src/commonTest/kotlin/com/zegreatrob/coupling/sdk/SdkSecretTest.kt)
  using a real issued credential. Read current pairs for A, deny B and
  confirm deletion ends access. Verify the access choice survives use.
- With that credential try saving a player and creating or deleting a
  secret. Verify denial, unchanged data and no usable new credential.
  Cover multiple mutation fields in one request. Confirm full access can
  perform an authorized write and legacy inputs and records retain it.
- Trace every server entry point accepting Party Secrets, including socket
  authentication and commands outside the party dispatcher. Cover distinct
  write paths or reject the restricted credential where enforcement is
  unavailable. A UI restriction or checking an operation name is insufficient.
- Exercise creation and listing in the client. Show the scope before copying
  the token and distinguish full and read-only entries after reload.

## Plan

1. Record and commit the start timestamp before substantial work.
2. Trace credential consumers. Ship creation, listing and enforcement
   together through storage, server, GraphQL and SDK with endpoint evidence.
   Ensure a restricted token cannot fall back to full access on rollback.
3. Let people choose and recognize access levels in Party Secrets using
   the supported SDK contract.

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
