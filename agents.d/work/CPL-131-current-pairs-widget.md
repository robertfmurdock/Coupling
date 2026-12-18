# CPL-131 — Publish a current-pairs dashboard widget with the Coupling client

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-18, low confidence):** 3 days.

Covers a compact renderer, refresh behavior, avatar integration, packaging
and a real board trial. Assumes dashboard image permissions are available
for final verification. Excludes waiting for that feature. Expect Kotlin
build and browser test waits. The largest uncertainty is how much existing
card presentation fits a self-contained module. [CPL-128](../work_completed/CPL-128-current-pairs-dashboard-panel.md)
tested the earlier sandbox only and offers little implementation timing evidence.

## Goal and constraints

A team looking at a shared dashboard can recognize who is working together
by familiar player cards and see the next rotation without reloading. Ship
the installable widget with regular client releases. Keep the existing
Current Pairs page and its download path unchanged. Leave editing, links,
the unpaired roster and board management outside the panel.

Target [DASH-18's request widget](https://github.com/robertfmurdock/ze-great-dashboard/blob/c9533b6/docs/widget-author.md#request-data-on-demand)
on a restricted board. With `ENABLE_PRERELEASE_FEATURES` enabled the operator
can install and review the panel. With it disabled preserve the existing
experience. No automatic installation, new Coupling navigation or promotion
to stable without owner approval.

**Audience matters.** Every board viewer can submit other request bodies
with the server's credential and inspect the complete JSON. Use a dedicated
[read-only Party Secret](../work_completed/CPL-129-read-only-party-secrets.md)
only where every viewer may read the party's data, including emails and
history. Never embed the secret in client assets, board YAML or screenshots.

## Feature flow

1. Today the [page query](../../client/src/commonMain/graphql/queries.graphql)
   supplies snapshots and the roster. [PairAssignments](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/pairassignments/PairAssignments.kt)
   overlays current players by ID. Preserve that rule and the original
   groups, including players missing from today's roster.
2. The [client build](../../client/build.gradle.kts) produces a self-contained
   ES module, security statement, manifest and generated integrity pins.
   Publish immutable assets through the existing client release, with a
   discoverable manifest and its pin for each version.
3. Operator approves the package, binds the exact Coupling GraphQL endpoint
   and server-held credential, and explicitly selects the party ID as
   `resource`. Supply a paste-ready board and grant example with placeholders.
4. On mount and refresh, the widget passes its own GraphQL query and
   `config.resource` as the party ID variable through `request(body)`.
   The dashboard adds the bearer. Coupling enforces party access.
   Select only fields needed for the cards. Use the roster and snapshot
   IDs internally. Show names grouped with their avatars.
5. The widget owns refresh. Start with one request every 30 seconds per
   mounted panel, no overlaps. Stop on teardown and ignore late results.
   Clear names on denied or failed reads, including GraphQL errors in HTTP
   200 responses. Expire a silent reading after 60 seconds and recheck on
   resume. These are starting values to evaluate against shared request limits.

## Acceptance evidence

- Compare the page and panel for the same synthetic party at narrow and
  wide panel sizes. Capture readable names, recognizable card grouping,
  a solo player, a trio, long names, a rename and a missing roster entry.
  Review the visual result with the owner before promotion.
- On a real sandboxed board, show a saved rotation replacing the old groups
  on the next poll. Distinguish an authorized empty set from unavailable
  data. Check wrong-party credentials, revocation, stale responses and
  recovery. Verify the old names and images disappear together.
- With [dashboard image approval](https://github.com/robertfmurdock/ze-great-dashboard/issues/109),
  show familiar avatars from reviewed providers. Respect disabled third-party
  avatars. Use a local fallback when permission is withheld, an image fails
  or a custom origin is unapproved. Review [PlayerCard](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/player/PlayerCard.kt)
  URL inputs before reuse. Some providers receive raw email today. Document
  exactly what leaves the frame and avoid sending raw email by default.
  Demonstrate allowed and blocked loads in the actual frame.
- Install from the built distribution using the documented steps. Verify
  integrity against served bytes, cross-origin downloads, independent loading
  without the app shell or external scripts, and immutable publication on
  retry. Use local release fixtures and a disposable party. Record which
  dashboard revision was exercised and any hosted verification still pending.

## Plan

1. Record and commit the start timestamp before substantial work.
2. Deliver a locally installable prerelease widget with the compact cards,
   local fallback, live query, refresh and failure states. Exercise it in
   the sibling checkout. Reuse page presentation where it fits the sandbox.
3. Add approved avatars and verify disclosure and fallback against the
   implemented image contract. Issue #109 is open. Keep this step pending
   until the dashboard supports it.
4. Integrate the reviewed package into client publication with the install
   example and artifact checks. Verify a clean install from release output.

## Execution Log

- 2026-12-18 — DASH-18 now provides authenticated server requests and
  CPL-129 supplies read-only credentials. This replaces the need for the
  new display API proposed in CPL-128 for boards with a trusted audience.
  Keep the requested party explicit and leave credentials with the host.
