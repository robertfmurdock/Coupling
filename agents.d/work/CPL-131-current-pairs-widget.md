# CPL-131 — Fit Current Pairs cards and backgrounds to the Dashboard panel

**Work card protocol: 4**

## Time

Started 2026-12-18 21:37 EST.

**Initial estimate (2026-12-18, low confidence):** 3 days.

Covers a compact renderer, refresh behavior, avatar fallbacks, packaging
and a real board trial under the existing sandbox. Expect Kotlin
build and browser test waits. The largest uncertainty is how much existing
card presentation can load independently of the application shell. [CPL-128](../work_completed/CPL-128-current-pairs-dashboard-panel.md)
tested the earlier sandbox only and offers little implementation timing evidence.

Initial closeout around 10:20 EST on 2026-12-21, when the local acceptance
trial finished on master at 9706ebe46. About 61 hours elapsed, roughly
2–4 focused hours estimated from the work log and commit clusters.
The gaps from Friday night to Saturday afternoon and Saturday afternoon
to Monday morning account for most of the elapsed time. Exact session
boundaries are uncertain. Reusing the cards and Dashboard proxy kept the
implementation small despite the change to publisher pages.

Reopened 2026-12-21 around 15:15 EST for the local Dashboard trial.

**Revised remaining-work estimate (2026-12-21; low confidence): 1 hour.**

This covers the dependency upgrade, local access scenarios and visual
review. The earlier local trial provides a fixture. Layout at the team
board’s actual size and browser startup are the largest uncertainties.
Hosted authorization remains a separate decision within this card.

**Revised remaining-work estimate (2026-12-21; low confidence): 4 hours.**

Covers local styling, responsive sizing and gallery checks after feedback.
Allow for browser and Kotlin build waits. This assumes Dashboard already
exposes enough appearance information to the frame. Any required host
change remains uncertain. Hosted authorization moved to CPL-135.

## Goal and constraints

**Remaining work after [CPL-134](../work_completed/CPL-134-party-access.md)** is responsive
sizing and backgrounds in the existing 5×2 Dashboard panel. The widget is
already published. At 2115×1440 the panel clipped player names. Keep board
positions unchanged. Keep the CPL-134 failure dance intact when editing the shared CSS,
renderer and gallery.
[CPL-135](CPL-135-team-board-current-pairs.md) owns production adoption.

A team looking at a shared dashboard can recognize who is working together
by familiar player cards and see the next rotation without reloading. Ship
the installable widget with regular client releases. Keep the existing
Current Pairs page and its download path unchanged. Leave editing, links,
the unpaired roster and board management outside the panel.

Target [the dashboard request widget](https://github.com/robertfmurdock/ze-great-dashboard/blob/8c0a092f5295efc18fb185e90e2106b600280cf7/docs/widget-author.md#request-data-on-demand)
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

- Use the [publisher page contract](https://github.com/robertfmurdock/ze-great-dashboard/blob/62c40c062b076a6abb5fce37d8af61ed47be49c8/docs/widget-author.md#publish-a-page).
  Serve versioned HTML and policy from the production application origin.
  Limit framing and verification to https://dashboard.zegreatrob.com.
  Keep application startup, sign-in, routing and sockets out of the page.
- Pin the shared Vite chunks in the HTML import map, the HTML and policy
  in the manifest, and the manifest in the board and page grant.
- Disclose numeric GitHub avatar requests as part of page approval. Show
  local initials while a portrait is missing, loading or unavailable.

## Feature flow

1. Today the [page query](../../client/src/commonMain/graphql/queries.graphql)
   supplies snapshots and the roster. [PairAssignments](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/pairassignments/PairAssignments.kt)
   overlays current players by ID. Preserve that rule and the original
   groups, including players missing from today's roster.
2. The [client build](../../client/build.gradle.kts) produces a widget entry,
   security statement and one pinned manifest. Generate the HTML import map
   for static and dynamic dependencies from final output bytes. Reuse
   unchanged content-addressed assets across releases. Publish scripts
   once under `coupling/shared/assets/` and the page and review files under
   `coupling/<client-version>/widgets/current-pairs/` with the regular client.
3. Operator approves the viewer policy and package, binds the exact
   Coupling GraphQL endpoint and server-held credential, and explicitly
   selects the party ID as `resource`. Supply a paste-ready board and grant
   example with placeholders. Require the exact page origin on the grant.
4. On mount and refresh, the widget passes its own GraphQL query and
   `config.resource` as the party ID variable through `request(body)`.
   Dashboard adds a configured bearer and rejects reads locally when it
   is missing. Coupling enforces party access on forwarded requests.
   Select only fields needed for the cards. Use the roster and snapshot
   IDs internally. Show grouped names immediately with familiar avatars and a local
   fallback wherever an image is unavailable.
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
- On a restricted board, show a saved rotation replacing the old groups
  on the next poll. Distinguish an authorized empty set from unavailable
  data. Check wrong-party credentials, revocation, stale responses and
  recovery. Verify the old names and images disappear together.
- In the real frame, exercise a numeric GitHub portrait and a failed
  image. Verify that the local fallback stays legible and loading or losing
  a portrait never delays a rotation or invalidates a successful reading.
- Install from the built distribution using the documented steps. Verify
  integrity against served bytes, cross-origin downloads, module MIME
  types, referrer policy, loading without the app shell and immutable
  publication on retry. Compare two builds differing only in a label.
  Distinguish unchanged published files from actual browser transfer savings
  using the [dashboard measurement procedure](https://github.com/robertfmurdock/ze-great-dashboard/blob/8c0a092f5295efc18fb185e90e2106b600280cf7/docs/widget-author.md#measure-an-entry-only-update).
  Use trusted HTTPS, local release fixtures and a disposable party. Record
  the dashboard revision, browser, cache headers, transferred bytes and any
  hosted verification still pending.

## Plan after reopening

1. Capture the packaged widget in Dashboard 0.46.0 using the [team board](../../deploy/dashboard/board.yaml)
   locally with synthetic data. Check what
   reaches the publisher frame first. Dashboard’s WidgetRequestPanel passes
   only the resource in config. Match card backgrounds to Dashboard settings.
   If the frame lacks a theme signal, document the gap before choosing
   a fallback. Compare contrasting board backgrounds with
   the browser preference held fixed. Check the space around the cards and
   keep names, empty and unavailable messages legible in both captures.
   Revisit the package test that currently expects black text on white.
2. Fit the existing 5×2 slot before considering a board layout change.
   Use both available height and width when choosing a player card size.
   Compare the existing 68 px cards with Coupling’s 50, 40, 35 and 25 px
   examples. Choose the largest readable size that fits. Check the visible
   panel on the board since the host can clip the frame.
3. Add before and after views to the local gallery. At 2115×1440 verify
   the team slot shows names and group boundaries. Resize down and back
   up without reloading. Compare a narrow trio, a pair with a long name,
   a solo player and a missing portrait. Keep the larger panel as a control.
   Review how the publisher page receives the prerelease flag before
   changing visuals. Preserve current rendering with the flag off.
4. Add a browser check that detects clipped names inside the visible
   panel. Check empty, loading and unavailable states alongside populated
   groups. Review the actual embedded widget with RoB before promotion.
   Keep captures local and hand the approved release to CPL-135.

## Initial outcome and closeout review

A restricted board can display a party’s saved groups and pick up the
next rotation without a reload. Installation remains manual. With
`ENABLE_PRERELEASE_FEATURES` disabled, the [page route](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/CurrentPairsPage.kt)
returns 404. Existing page navigation and downloads are unchanged.
Hosted verification and owner visual review remain for promotion.
The [operator guide](../../client/widget/README.md) owns the installation,
trust, retirement and credential instructions.

### Component map and test walkthrough

1. **Build.** The [client tasks](../../client/build.gradle.kts) run the
   [Vite plugin](../../client/vite/vite.config.mjs) with a second entry.
   The new [packager](../../client/widget/package.mjs) turns its reachable
   files into pinned HTML and operator files.
   [The board embeds the exact reviewed bytes](../../client/widget/package.test.mjs#L42)
   compares the board manifest and server grant.
2. **Publication.** [ClientPublicationTask](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTask.kt)
   extends the immutable writer to publish the versioned package before
   the app index. [Widget retry](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTest.kt#L113)
   verifies reuse of shared scripts. [A conflicting widget](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTest.kt#L133)
   preserves the original manifest and prevents index publication.
3. **Server.** [ConfigureRoutes](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/ConfigureRoutes.kt)
   mounts the new versioned page handler.
   [disabledAndRetiredPagesHaveNoSource](../../server/src/jsTest/kotlin/com/zegreatrob/coupling/server/express/route/CurrentPairsPageTest.kt#L20)
   covers the gate. [The prerelease route preserves pinned bytes](../../server/src/packedTest/js/current-pairs.test.mjs#L16)
   compares HTML and policy bytes and checks Dashboard framing, CORS,
   MIME types, cache and referrer headers through packaged Express.
4. **Dashboard.** The new [bootstrap](../../client/widget/page.mjs) connects
   the port to the [poller](../../client/src/jsMain/javascript/current-pairs.mjs).
   [The built page exchanges the selected party](../../client/widget/current-pairs.test.mjs#L54)
   checks the handshake and matching reply. Dashboard adds the bearer
   server-side. [A silent refresh](../../client/widget/current-pairs.test.mjs#L134)
   expires cards after a minute without overlapping requests.
5. **Client.** [CurrentPairsWidget](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/CurrentPairsWidget.kt)
   uses [currentPlayers](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/pairassignments/CurrentPlayers.kt)
   extracted from PairAssignments and [assignedPairCards](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/pairassignments/AssignedPairCards.kt)
   extracted from AssignedPair. [Roster overlay](../../client/widget/current-pairs.test.mjs#L99)
   checks names and saved grouping. [PlayerCard](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/player/PlayerCard.kt)
   accepts a portrait slot. [Only a successful numeric GitHub avatar](../../client/widget/current-pairs.test.mjs#L153)
   checks fallback, image load and removal on denial.

The whole-card review covered architecture, code style, Testmints,
Gradle best practices, Modern Web Guidance and the rendered layouts.
Kept explicit package task ordering and the two resolved test directory
paths. Both refer to local build outputs and the publication task has
the required producer dependency. No runtime changes were needed.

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
- 2026-12-18 — Dashboard `8c0a092` includes [optional images](https://github.com/robertfmurdock/ze-great-dashboard/issues/109),
  [larger graphs](https://github.com/robertfmurdock/ze-great-dashboard/issues/111),
  [scoped and subpath imports](https://github.com/robertfmurdock/ze-great-dashboard/issues/112)
  and [exact module queries](https://github.com/robertfmurdock/ze-great-dashboard/issues/113).
  These are available in the incubating contract. The validator accepted
  an 11,216-byte sample manifest with the existing page's 45 local imports,
  21 CDN mappings (12 with queries) and two image origins. The sample used
  real local digests and placeholder CDN pins. It established format fit
  only. The React CDN responses import further modules, so the application's
  import map alone cannot establish a complete executable package.

### 2026-12-18 — Local request panel

- A direct import of PairAssignments would mount PartyBrowser, drag and
  drop, editing controls, the unpaired roster and ServerMessage. PlayerCard
  relies on Emotion, application assets and a session preference. Its
  DiceBear, Multiavatar and Robohash paths can contain raw email. The
  sandbox has neither the app context nor its session storage. Chose a
  native entry (removed in the shared Vite revision) with zero imports,
  mirroring the green cards, gold edges and saved group boundaries. This
  costs a second view to maintain. Compare it against the page when the
  overlay rule or card design changes.
- The first cut weighs 4,714 bytes (1,775 with gzip -n). This is a file
  measurement only. A label change invalidates the entire entry. At this
  size a split would save at most that compressed payload on a warm update
  and add a dependency to cold startup. Measure before introducing chunks.
- One map per reply, one lookup per saved player. An absent roster member
  keeps their snapshot. A present member without an image clears an old
  image. Compare only the projected names and avatar URLs in group order
  to avoid rebuilding the DOM and retrying blocked images on every poll.
  A failed image therefore stays local until the view changes or remounts.
  Only numeric GitHub avatar paths from imageURL qualify, dropping queries.
  No email, avatar seed or guessed URL. This limits real avatar coverage.
  The board controls approval independently of Coupling session storage.
- One immediate read, then two attempts per minute per mounted panel plus
  visibility returns. Skip pending reads. Start the minute of freshness
  when sending, so slow replies spend their own budget. A separate timer
  clears stale cards even if a promise hangs. A permanently pending request
  needs host rejection or remount before polling can recover.
- Chrome 159.0.8154.113, standalone synthetic fixture. At 280 px a 4.5rem
  basis split the trio into two plus one, suggesting the wrong grouping.
  At 4rem all three fit together, and six cards in three groups took 392
  instead of 499 px vertically. At 850 px the same groups took 136 px.
  No horizontal overflow. This was outside the dashboard frame.
- The local module and its Node fixture stay outside Vite and publication.
  Both flag states leave the app unchanged. Next verify a pinned package
  against dashboard 8c0a092. ClientPublicationTask copies assets recursively
  but publishes only index.html by version. The flag belongs to the server
  at runtime. Keep prerelease discovery separate from immutable asset URLs.

### 2026-12-18 — Local package and frame evidence

- [Package review](../../client/widget/README.md) describes the generated
  board and grant. Generate both from the same binding to preserve exact
  manifest bytes including its newline. The dashboard example silently
  defaults to public viewers. Its CLI exposed that on our first trial.
  Added an explicit OIDC group placeholder and verified a non-public
  fingerprint with incubation enabled and rejection when disabled. The
  operator still has to verify membership. Never copy approval automatically.
- The dashboard 8c0a092 reader accepted the 728-byte manifest. Chrome
  159.0.8154.113 loaded the generated JS with the sibling's createWidgetFrame,
  bootstrap, CSP and MessageChannel. Playwright intercepted HTTPS URLs locally
  with JavaScript MIME, wildcard CORS and no-referrer. Synthetic host replies
  advanced through a rotation and denial with a controlled browser clock.
  Without approval no image reached the network. With approval one portrait
  loaded and one failed. Denial removed both. The query validated against
  the server SDL. This exercises the frame, not live grants or authentication.
- Changing only “Loading” to “Getting” preserved the 1,053-byte statement
  and changed the entry URL, manifest, pin, board and grant. No JS reuse
  across that update. Interception disables browser caching, so no transfer
  savings claimed. No release upload or cloud changes.
- Remaining evidence includes a restricted authenticated board, disposable
  party, real rotation and revocation, page comparison, trusted HTTPS cache
  trial and immutable release retry. Check hosted headers before promising
  installation. This package is outside the release directory.

### 2026-12-18 — Dedicated CDN path and transfer cost

- Owner selected a dedicated path on the client CDN. A read-only GET of
  rolldown-runtime-Dl_DZoUm.js under coupling/shared/assets with Origin null
  gave JavaScript MIME and one-year immutable caching. Neither 200 nor the
  conditional 304 included CORS permission or Referrer-Policy. CloudFront
  E3B4H38HNI9I4H had only the default behavior. CouplingAssetsCORS lists
  three app hosts. Do not widen access for unrelated files.
- Publish through ClientPublicationTask under coupling/widgets/current-pairs/.
  Reuse ImmutableS3Objects for create-only writes and byte comparisons on
  retry. Code and statement have content keys. Board, grant, manifest and
  pin share the release version. Upload the index last. A conflicting widget
  now stops the client release. Keep the stable page and its requests
  unchanged. The dashboard gates installation. The artifacts are public
  and include no credentials or party data. The final manifest is 744 bytes.
- Trusted local HTTPS, Chrome 159.0.8154.113, dashboard 8c0a092 frame,
  fresh profile, localhost:57493 and static.localhost:57492. Same tab,
  cache enabled, no interception, strong quoted SHA-256 ETags, no-cache,
  wildcard CORS and no-referrer. Tested the entry bytes directly with local
  URLs and real integrity pins. Loading, Getting, Getting each showed the
  expected label then Ada. Browser and edge both saw 200 on all three.
  No If-None-Match, no Referer, 4,714 uncompressed body bytes each, 14,142
  total. Even a repeat saved zero bytes here. This supersedes the earlier
  assumption that splitting the entry might save warm transfers in this
  frame. The statement was outside this frame trial. Recheck on hosted
  displays before assuming identical caching.
- Local release fixture covers identical retry and conflicting code. Owner
  CDN configuration, hosted header checks, actual release, authenticated
  board trial and page comparison remain open. No cloud writes or push.
- Capacity at dashboard 8c0a092 ([widget exchange](https://github.com/robertfmurdock/ze-great-dashboard/blob/8c0a092f5295efc18fb185e90e2106b600280cf7/packages/server/src/widget-exchange.ts)):
  60 starts per rolling minute and four concurrent calls per instance,
  shared across viewers and grants. Five-second upstream timeout and
  256 KiB response cap. Ten steady displays consume 20 starts/minute
  before resumes or other panels. Thirty leave no headroom. Even five
  synchronized starts can hit the concurrency limit. Keep 30 seconds
  for the small trial. If real boards synchronize, measure busy responses
  before adding jitter or a coordinator.

### 2026-12-18 — One Vite build, shared Kotlin cards

- Owner rejected maintaining a second UI. Removed the hand-written DOM
  renderer. Optimizing for a tiny entry first had left two places to change
  the appearance and roster rules. Keep the shared implementation even
  with a larger first load. Earlier single-file measurements describe the
  discarded prototype.
- The [Vite config](../../client/vite/vite.config.mjs) emits an additional
  strict entry in the normal production build. The
  [adapter](../../client/src/jsMain/javascript/current-pairs.mjs) owns
  request, polling and React root lifetime. Import the compiler's per-file
  export because the aggregate Kotlin module calls main. The
  [Kotlin view](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/CurrentPairsWidget.kt)
  builds the domain groups and uses the same currentPlayers lookup,
  assignedPairCards layout, alternating tilts, PlayerCard and CardHeader
  as the page. The lookup indexes the roster once and preserves the first
  matching ID. Page editing, pin controls and drag providers stay outside.
- Only the portrait slot is sandbox-specific. Replacing an image URL for
  the same player needs a new image element so a previous successful load
  cannot expose a broken replacement. The widget stylesheet drops the
  page's decorative overlay request and allows multiline labels. In the
  dashboard frame a long name went from 6.85px on one line to 11.2px on
  two. A trio, solo and pair fit at 280 by 364 and 850 by 165 without
  horizontal scrolling. Both image permission states, a failed avatar,
  rotation and denial used synthetic host replies.
- The page keeps its CDN map. The dashboard maps six bare imports to
  Vite outputs built from installed packages. Wildcard re-exports lost
  named CommonJS exports in the production build. Explicit named exports
  worked. Review widgetPackages when a new external is used. The packaged
  test loads the real graph with its mappings. Vite follows static and
  dynamic edges and fails on unknown externals. The package task pins the
  original bytes and filenames. The same create-only writer publishes all
  scripts under the dedicated path. The page and widget can share build
  output without sharing cache URLs.
- Final local measurement, Vite production output. 123 JS files including
  lazy chunks across the build. The frame uses 18, of which nine also
  appear in the app HTML (506,684 bytes). Frame JS totals 745,427 bytes,
  231,772 summing gzip level 6 per file, with a 4,217-byte manifest.
  Compression is a size estimate. The frame loaded without the app shell.
- Chrome 159.0.8154.113, dashboard 8c0a092 frame, trusted HTTPS on
  localhost:60090 and static.localhost:60089. Same tab, fresh profile,
  no interception, no-cache, strong ETags, wildcard CORS, no-referrer.
  Loading → Getting changed only the JS entry among the scripts. All 17
  imports were byte-identical. On first load, label change and repeat,
  each displayed Ada, each delivered 18 scripts and 745,427 body bytes,
  with zero conditional requests. Polls reuse the mounted code. Prioritize
  avoiding unnecessary remounts and measuring hosted compression over
  splitting more chunks. These observations cover script bodies only.
- The authenticated board, owner visual review and hosted checks remain
  open. No deployment or promotion. The dashboard validator accepted the
  restricted example in prerelease mode and rejected it in stable mode.

### 2026-12-18 — Derive sandbox exports from the widget

- Removed the second package and export inventory. The page’s existing
  cdn.settings.json identifies externals. During module loading Vite walks
  the widget’s local dependencies and uses its parser to collect their named
  and default imports. The final emitted graph still determines the files
  to pin. This keeps discovery separate from hashing and handles aliases
  using the imported name. Namespace imports from CDN packages would need
  different CommonJS handling and currently fail with a build diagnostic.
- A temporary import of React’s version and marked reproduced the missing
  package error with the old config. The new build supplied both bindings
  without a config edit. Removed the probe. The normal package compared
  byte-for-byte equal to the previous build, including every pin. The
  fixture now checks resolved module URLs against the pinned files so a
  locally installed npm dependency cannot mask a missing mapping.

### 2026-12-18 — One URL per Vite script

- Supersedes the dedicated widget path decision. As publisher we chose
  the client's one-year immutable caching for all hashed scripts. The
  manifest pins the bytes in Vite output directly. Removed the widget
  script copies, directory sweep and second upload loop. The release
  verifies shared assets, writes the five review files, then the index.
  The policy URL includes the version, so even an unchanged graph gets
  a new manifest pin and needs a matching grant on upgrade. Existing
  boards stay on their chosen version.
- This departs from Dashboard's code revalidation advice. Withdrawing
  cached code is unreliable. Revoke access at the grant and Party Secret,
  and reload boards. A viewer can retain data already delivered.
- Chrome 159.0.8154.113, Dashboard 8c0a092f, trusted local HTTPS with
  wildcard CORS, no-referrer, strong ETags and no interception. Repeated
  page modulepreloads of the nine common URLs (506,684 uncompressed
  bytes) produced nine 304s under no-cache and zero requests under
  immutable caching. After those preloads each of two fresh sandbox
  mounts still fetched all 18 scripts with 200s under either policy.
  Same URLs simplify publication. We saw no cross-frame transfer saving.
  Separately, the frame with simulated replies rotated players and
  cleared the display on denial with image approval both off and on.
- Live CloudFront still uses one default behavior with restricted CORS.
  Owner setup needs public credential-free CORS and no-referrer for
  shared JS and versioned widget metadata, with caching disabled for
  metadata. Verify hosted headers and pins after publication. Real
  authenticated grant withdrawal and owner visual review remain open.

### 2026-12-19 — Installed Dashboard and publisher page trial

- [Dashboard tools 0.43.0](https://www.npmjs.com/package/@continuous-excellence/ze-great-dashboard-tools/v/0.43.0)
  with Playwright 1.66.1 and Chromium 161.0.8219.4 works without a sibling
  checkout. Use `startDashboard` for this build. Give it the generated
  manifest verbatim, its matching grant with the same test endpoint and
  resource as the panel, and a disposable bearer. Serve the pinned files
  at their manifest URLs with Playwright and use a local HTTPS service for
  replies. Trust its test CA in the Dashboard child via `caFile`. Only use
  synthetic data on the public loopback fixture.
- The shorter `showWidget` helper rebuilds the manifest from relative
  filenames and drops our six bare import names. No proxy request arrived.
  Removing just those names and repinning reproduced the failure. With
  the exact local manifest, the packaged sandbox displayed Ada, then Sam,
  cleared names on 401 and recovered with Pat. The local service observed
  the expected party ID and bearer through the real proxy. This exercised
  simulated replies, not a saved Coupling rotation or Party Secret revocation.
  [DASH-31](https://github.com/robertfmurdock/ze-great-dashboard/blob/62c40c062b076a6abb5fce37d8af61ed47be49c8/docs/work/active/DASH-31-vite-widget-plugin.md)
  still describes a proposed plugin. Keep the automatic Vite pins for now.
- [Publisher pages](https://github.com/robertfmurdock/ze-great-dashboard/blob/62c40c062b076a6abb5fce37d8af61ed47be49c8/docs/widget-author.md#publish-a-page)
  worked in a temporary wrapper around the same render function. The page
  used the manifest's import map and digests, a MessageChannel and a
  page_origin grant. A separate trusted local HTTPS origin served the page
  and all scripts. Only HTML and policy allowed the Dashboard origin via
  CORS. With no request interception and real 30-second polls the same
  rotation, denial and recovery worked. Server logs showed 18 immutable
  script GETs on first load and zero on a second board navigation. Each
  load fetched the policy once and HTML twice for verification and navigation.
  This measures reuse within one board, not reuse after visiting Coupling.
- A page would let us avoid wildcard CORS for scripts if we serve
  scripts alongside it or allow its exact origin on the CDN. The existing
  CDN is shared. A path does not isolate its storage or deployers. Before
  adopting page mode, choose a dedicated publisher origin and review who
  can deploy there. The page controls its own network access and avatars.
  Dashboard's module image grant no longer protects viewers. A pinned HTML
  verification fetch also cannot guarantee the subsequent navigation bytes.
  No hosting or production permission changes made.
- [Release 1.1.1064](https://assets.zegreatrob.com/coupling/1.1.1064/widgets/current-pairs/manifest.json)
  served matching manifest, board, grant, policy and all 18 script pins.
  The scripts had JavaScript MIME and one-year immutable caching, the
  policy had no-store. None of those 19 responses supplied CORS permission
  or Referrer-Policy for Origin null. The hosted module remains blocked.

### 2026-12-19 — One prerelease publisher page

- The owner accepted the shared application origin. The existing CDN
  returned the exact prerelease origin on a shared script GET. This
  supersedes the proposed wildcard CDN change. Express serves the reviewed
  HTML and policy unchanged from the requested numeric release. No main
  app initialization, Auth0 injection or request credential forwarding.
  Only the designated Dashboard origin gets framing and verification
  permission. Add vulnerable versions to the server's retired set to
  withdraw them without forcing all boards onto the latest release.
- This places trust in code on the prerelease origin, where Auth0 uses
  local storage. The page confines network access to shared scripts
  and numeric GitHub portraits and uses Dashboard's port for party data.
  One approval covers the whole page. Dropped the separate image grant
  and kept the existing renderer, including the initials fallback.
- Dashboard tools 0.43.0 and Chromium 161 loaded the generated page with
  local routes simulating the production origins, the real Dashboard
  proxy and synthetic HTTPS replies. One portrait loaded and a second
  failed. Real 30-second polls showed Ada, Sam, unavailable on 401, then
  Pat. All four requests used the selected party and disposable bearer.
  The hosted page, actual Party Secret revocation and review of a real
  restricted board remain open. No automatic board or CDN change.

### 2026-12-19 — Simplify the entry and protect the page contract

- Vite can emit `current-pairs.mjs` directly. Discover the widget's
  dependencies when Vite parses that entry and record its name in the
  emitted graph. This removes the virtual entry wrapper and the package
  script's reliance on the first file being the entry. The app index and
  all six operator files compared byte for byte equal before and after.
  Keep the dependency walk. The app maps packages to esm.sh, whose
  transitive imports are outside our local pins. The widget still needs
  explicit CommonJS exports from the installed packages.
- Testmints review found that direct renderer tests bypassed the page
  handshake. The client test now runs the generated bootstrap with a real
  MessageChannel and simulated Dashboard parent. A wrong greeting failed
  before startup. Removing reply ID matching displayed Sam instead of Lee.
  Refresh cases establish a visible reading before failure or expiry.
  The publication conflict must identify the exact manifest key.
- `:server:testCurrentPairsPage` exercises the packaged Express application
  with a loopback asset source. It compares the served bytes and checks
  the frame, CORS, cache and content headers. A temporary wildcard frame
  policy failed that check. These tests use existing Node runners and
  do not require Dashboard installation, live data or hosting.

### 2026-12-21 — Restricted board and visual comparison

- Dashboard tools 0.43.0, Chromium 161.0.8219.4 and the local Coupling
  HTTPS stack at 9706ebe46. Used the generated manifest and page bytes,
  simulated publisher and CDN origins, a local OIDC issuer with signed
  tokens, a group-restricted board and the real Dashboard proxy. Anonymous
  and out-of-group board reads returned 401 and 403 respectively. The
  selected party’s read-only secret displayed “No current pairs” before
  the first save. A second party’s secret displayed “Pairs unavailable”.
- Saved a pair, trio and solo, renamed Lee to Leona and removed Sam from
  the roster. Both Current Pairs and the frame showed Ada with Leona,
  Alexandria Montgomery with Kai and Mo, and Sam alone. Local captures
  used 375×950 and 1050×950 page viewports (full-page images 823×1169
  and 1050×979), and 280×500 and 850×500 frames in a 1440×900 board.
  The narrow app page extends beyond its viewport and wraps the trio.
  The panel kept each group together, with 371 and 176 px of content
  height respectively and no horizontal scrolling. The long label wraps
  tightly beside Kai. A local portrait fixture served Ada’s numeric
  GitHub URL. Other panel cards used initials. Captures stayed local.
- The next real poll, about 28 seconds after saving, showed Leona with
  Mo and Kai with Sam and Ada without reloading. Revoked the secret
  with Ada’s portrait visible. At the next poll 30 seconds later the
  frame displayed “Pairs unavailable” with zero cards or images. A new
  read-only secret restored the saved reading on a fresh board mount.
  Deleted both disposable parties. No hosted installation or promotion.

### 2026-12-21 — Dashboard integration after closeout

- Coupling promoted the opt-in page in `545830bf1`. The production route
  now serves both flag states. Dashboard still requires preview enabled.
  The [team board](../../deploy/dashboard/board.yaml) pins prerelease
  1.1.1068 with `resource: unconfigured`. Its deployment supplies no widget
  grant or bearer. Switching to production requires reviewing the new
  manifest, endpoint, page origin and party ID together.
- Coupling pins Dashboard AWS 0.44.1. With Dashboard checked out at
  `004729e`, its local CLI accepted the team board and generated board in
  preview. The team board fingerprint matched the approved policy for all
  authenticated viewers. The generated example restricts access by group.
  No hosted installation was verified.
- DASH-37 explains missing approval without identifying the cause. DASH-38
  display-only pages lack the request channel Current Pairs uses. DASH-39
  anonymous requests supply no upstream credential. Keep the existing
  request page and dedicated read-only Party Secret for private data.
- The DASH-40 [Lambda composition example](https://github.com/robertfmurdock/ze-great-dashboard/blob/004729e016f9da4c9bbd56e2172b6881356fae60/examples/aws/compose.mjs#L38-L49)
  rejected our generated grant against the local packaged release. It accepts
  exactly four fields. Our [packager](../../client/widget/package.mjs) adds
  a fifth, `page_origin`, which the [runtime](https://github.com/robertfmurdock/ze-great-dashboard/blob/004729e016f9da4c9bbd56e2172b6881356fae60/packages/server/src/allowlist.ts#L298-L312)
  requires to match the manifest page URL’s origin.
- Before enabling data, decide whether every authenticated viewer may
  submit arbitrary GraphQL requests and read the party’s emails and history.
  Use a restricted deployment if needed. For hosted setup, adapt composition
  to validate all five fields, resolve a dedicated bearer map separately
  from GitHub credentials and use the same composed template for dry-run
  validation and deployment. The packaged handoff points to the original
  template. Keep the grant and audience approval independent of board edits.

### 2026-12-21 — Reopened for Dashboard integration

RoB requested that the Dashboard upgrade and visual trial stay on
CPL-131. The original closeout above describes the first trial. The
current baseline includes production promotion, a team panel without
a grant and the two-row correction in `4c47db38d`. Dashboard 0.44.1
rejects an explicitly anonymous grant at startup.

### 2026-12-21 — Local access trial with Dashboard 0.45.2

- Updated the AWS dependency and matching board schema. The packaged
  viewer policy is unchanged. The published request page and resource
  in the team board remain pinned and unconfigured.
- Local Chromium with a group-restricted test issuer and generated
  widget bytes distinguished viewer denial (403) from missing approval.
  No grant, an origin mismatch and a missing named bearer each produced
  “Page approval unconfirmed” without loading the page. Changing the
  policy or HTML bytes separately stopped the frame before GraphQL.
- An explicit anonymous grant loaded the page and sent no Authorization
  header. Local Coupling returned 401. A different party’s secret returned
  HTTP 200 without the selected party. The correct read-only secret showed
  an empty party and then six players in three groups after a save and
  remount. Revoking it removed the cards at the next poll. A fresh secret
  restored them. Disposable parties were deleted.
- The browser screenshots exposed white status text against a white
  frame and clipped names on the two-row board. At 2115×1440 with other
  network sources offline the frame measured 845×112 for 176 px of
  content. Expanded panel captures used a 1120×610 viewport. These
  observations are local and do not verify hosted authorization.

### 2026-12-21 — Make status messages visible in new widget releases

- RoB approved the contrast fix. The generated page now pairs a white
  background with black text. The [built-page test](../../client/widget/current-pairs.test.mjs#L99)
  checks computed colors. Earlier assertions only looked for text in
  the DOM and missed the white-on-white result. The HTML change updates
  the manifest pin. Previously published pages retain their original bytes.
- Chromium captures with Dashboard 0.45.2 showed “Pairs unavailable”
  after anonymous, wrong-party and revoked reads and “No current pairs”
  for an authorized empty party. After a new read-only secret the cards
  reappeared. Local captures are under `build/CPL-131/` and stay local
  at the owner’s request. The publisher URLs served local release files,
  the issuer was simulated and unrelated board sources were offline.
- At 2115×1440 the existing 5×2 slot hid the names. A local-only 5×4
  slot at (0, 8) with both release panels stacked on its right gave
  267 px of frame height and displayed all groups. The long label is
  tight next to Kai. Review this tradeoff before changing board positions.

2026-12-21 — After gallery review, prioritize smaller cards in the
existing slot and backgrounds that follow Dashboard settings. Keep
the board positions unchanged. [CPL-134](../work_completed/CPL-134-party-access.md)
tracks the party access failure design separately.

2026-12-21 — The team board now uses 1.1.1083. RoB confirmed legible
unavailable text, which does not establish that player names fit or
backgrounds match. The earlier 5×4 experiment remains a comparison only.
The [corrected scope](../direction-log.md#2026-12-21--widget-recovery-dance)
keeps animation work on CPL-134 and live verification on CPL-135.

### 2026-12-22 — Responsive preview in the existing team slot

Dashboard Tools 0.46.0 now comes from the client test dependencies.
[The package test](../../client/widget/package.test.mjs) uses the real
board positions and synthetic replies. At 2115×1440 the 845×112 frame
had 176 px of content. The longest name reached 165 px. The preview
uses 50 px portraits there, with room for two lines. It keeps a trio,
pair and solo together at 280×500 and grows back at 850×500.

Dashboard sends no board colors to the page. Chromium painted a white
canvas until the page matched Dashboard's dark color scheme. Transparent
gaps now expose the panel surface. Compared the normal surface with a
light CSS override while keeping the browser preference light. Status
text has its own white backing. The failure dance and pause control remain.

The [package guide](../../client/widget/README.md) describes the build-time
gate and local captures. Review the embedded preview with RoB before
promotion. No board edits, hosted trial or grant changes in this slice.

### 2026-12-22 — Keep playing cards uniform and share the loading screen

Owner review superseded the 50 px portrait treatment. The preview now
scales the whole group of 68 px `PlayerCard` components. Card dimensions
stay equal across names, including the long two-line example. That name
is small at team scale. Review legibility with RoB. Any further label
work belongs to the [shared component](../context/PLAYBOOK_CODE_STYLE.md#visual-character).

The panel and regular page share [LoadingScreen](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/demo/LoadingScreen.kt).
The route keeps its frame controls. The preview loads the portraits and
overlay from the shared client assets. The package test holds the first
reading, observes a card swap, enables reduced motion and captures the
initial pose before releasing the reading. The local gallery is at
`client/build/reports/current-pairs/index.html`. Dashboard's own header
is partially clipped above “Page ready” in the panel capture.

### 2026-12-22 — Use Coupling's Kotlin/JS query and loader conventions

The [widget](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/CurrentPairsWidget.kt)
now owns the React root, query and refresh effects. The JavaScript entry
connects Vite assets and the Dashboard port. The route-specific
`CouplingQuery` requires a full SDK dispatcher and page actions. The
widget uses the same underlying `DataLoader`, `ActionCannon` and `GqlQuery`
with a read-only Dashboard transport. Apollo generates both the document
and response adapter. No new GraphQL fields.

The [Kotlin test](../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/DashboardPairsTest.kt)
checks roster replacement and group preservation. Mapping inside the loader
keeps malformed groups on the unavailable and recovery path. The packaged
tests use the Dashboard port and a controlled clock. Local production
scripts reachable from the widget grew from 784,421 to 894,807 bytes
uncompressed. This measures pinned files, not browser transfer.

### 2026-12-22 — Simplify refresh and expiry

The widget follows the [SecretExpiration](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/party/SecretView.kt)
pattern for Kotlin time and cancellable effects. `DataLoader` owns each
request. The view retains the last result during a refresh because the
loader's pending state has no value. Its minute starts when the request
starts. Resuming during a stalled request checks expiry immediately and
leaves that request in flight.

Portrait URL policy is covered in Kotlin. The packaged tests exercise
image loading, the Dashboard port and browser timing, including a reading
received between polls. The Dashboard tools still have no Vite plugin for
the widget's local CommonJS exports, so the build keeps automatic discovery.
The preview remains gated.

### 2026-12-22 — Short, narrow frames

At 280×300 the third group's label fell below the frame. The
[resize check](../../client/widget/package.test.mjs) now visits that size
before growing to 280×500 and 850×500. The [preview](../../client/widget/preview.css)
budgets height for three rows when the frame is narrow and at least
three groups are present. The minimum scale still limits how many rows
can fit. Review the long two-line name in the local gallery with RoB
before promotion.
