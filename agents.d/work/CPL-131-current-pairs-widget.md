# CPL-131 — Publish a current-pairs dashboard widget with the Coupling client

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-18, low confidence):** 3 days.

Covers a compact renderer, refresh behavior, avatar fallbacks, packaging
and a real board trial under the existing sandbox. Expect Kotlin
build and browser test waits. The largest uncertainty is how much existing
card presentation can load independently of the application shell. [CPL-128](../work_completed/CPL-128-current-pairs-dashboard-panel.md)
tested the earlier sandbox only and offers little implementation timing evidence.

## Goal and constraints

A team looking at a shared dashboard can recognize who is working together
by familiar player cards and see the next rotation without reloading. Ship
the installable widget with regular client releases. Keep the existing
Current Pairs page and its download path unchanged. Leave editing, links,
the unpaired roster and board management outside the panel.

Target [the dashboard request widget](https://github.com/robertfmurdock/ze-great-dashboard/blob/f96453a/docs/widget-author.md#request-data-on-demand)
on a restricted board. With `ENABLE_PRERELEASE_FEATURES` enabled the operator
can install and review the panel. With it disabled preserve the existing
experience. No automatic installation, new Coupling navigation or promotion
to stable without owner approval.

**Audience matters.** Every board viewer can submit other request bodies
with the server's credential and inspect the complete JSON. Use a dedicated
[read-only Party Secret](../work_completed/CPL-129-read-only-party-secrets.md)
only where every viewer may read the party's data, including emails and
history. Never embed the secret in client assets, board YAML or screenshots.

## Implementation boundary

- Target the [native module contract](https://github.com/robertfmurdock/ze-great-dashboard/blob/f96453a/docs/widget-author.md#reuse-code-across-request-panel-releases).
  Export `render({ container, config, request })` and return cleanup. Keep
  Coupling's existing card presentation and grouping rules wherever practical.
  Leave application startup, routing, sign-in and sockets out of the widget.
- Treat [the dependency count](https://github.com/robertfmurdock/ze-great-dashboard/issues/111)
  and [external image support](https://github.com/robertfmurdock/ze-great-dashboard/issues/109)
  as adjustable dashboard constraints. Do not merge chunks, rewrite cards,
  add an image proxy or implement a loader just to fit the current preview.
  Report an actual blocker with a minimal example for the dashboard owner.
  Continue independent work without weakening integrity or audience checks.
- Check the built entry's transitive imports early. The current app uses
  bare specifiers such as `react/jsx-runtime` and `@emotion/css` outside
  the preview's alias syntax. Check what the widget actually emits before
  changing the build. Prefer ordinary relative imports for local chunks.

## Feature flow

1. Today the [page query](../../client/src/commonMain/graphql/queries.graphql)
   supplies snapshots and the roster. [PairAssignments](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/pairassignments/PairAssignments.kt)
   overlays current players by ID. Preserve that rule and the original
   groups, including players missing from today's roster.
2. The [client build](../../client/build.gradle.kts) produces a widget entry,
   security statement and one pinned manifest. Generate `widget.imports`
   for static and dynamic dependencies from final output bytes. Reuse
   unchanged content-addressed assets across releases. Publish through
   the regular client release with a discoverable manifest and pin.
3. Operator approves the viewer policy and package, binds the exact
   Coupling GraphQL endpoint
   and server-held credential, and explicitly selects the party ID as
   `resource`. Supply a paste-ready board and grant example with placeholders.
4. On mount and refresh, the widget passes its own GraphQL query and
   `config.resource` as the party ID variable through `request(body)`.
   The dashboard adds the bearer. Coupling enforces party access.
   Select only fields needed for the cards. Use the roster and snapshot
   IDs internally. Show grouped names immediately. Use familiar avatars
   where permitted and a local fallback wherever an image is unavailable.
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
- Exercise the cards with working avatars and with all images blocked.
  A local fixture suffices for the working case until #109 is available.
  Verify that each card remains legible with a local fallback and that
  loading or losing an avatar never delays a rotation or marks a successful
  reading as failed. Respect disabled third-party avatars.
- Install from the built distribution using the documented steps. Verify
  integrity against served bytes, cross-origin downloads, loading without
  the app shell, and immutable publication on retry. Compare two builds
  with only a widget label changed. Record which modules were reused.
  Use local release fixtures and a disposable party. Record the dashboard
  revision, serving headers and any hosted verification still pending.
  If the preview rejects the package solely on count, exercise the normal
  output in a local host fixture and record the real-board check as pending.
  Confirm installation on a compatible dashboard before claiming support.

## Plan

1. Record and commit the start timestamp before substantial work.
2. Build a local prerelease entry that renders representative groups in a
   panel fixture. Inspect imports, sizes and pins. Keep test data out of
   the release. Check that loading the cards does not start the app.
3. Connect the explicit party query, refresh and failure states. Exercise
   the package on a restricted board in the sibling checkout.
4. Integrate the reviewed package into client publication with the install
   example and artifact checks. Verify a clean install from release output.

## Execution Log

- 2026-12-18 — DASH-18 now provides authenticated server requests and
  CPL-129 supplies read-only credentials. This replaces the need for the
  new display API proposed in CPL-128 for boards with a trusted audience.
  Keep the requested party explicit and leave credentials with the host.
- 2026-12-18 — [Dashboard #109](https://github.com/robertfmurdock/ze-great-dashboard/issues/109)
  would allow more avatars to load. The widget can ship and this card can
  close under the current image policy. If enabling external providers,
  review [PlayerCard](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/player/PlayerCard.kt)
  URL inputs, disclose what leaves the frame and avoid sending raw email
  by default.
- 2026-12-18 — DASH-23 supports pinned native imports. This supersedes the
  single-file assumption. A local production build had 45 transitive local
  dependencies for the page and 25 for PairAssignmentsKt. Both imported
  the app entry. Measure the widget separately and leave preview limits
  with the dashboard.
