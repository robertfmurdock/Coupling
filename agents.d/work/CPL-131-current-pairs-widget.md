# CPL-131 — Publish a current-pairs dashboard widget with the Coupling client

**Work card protocol: 3**

## Time

Started 2026-12-18 21:37 EST.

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
  Serve versioned HTML and policy from the prerelease application origin.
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
   The dashboard adds the bearer. Coupling enforces party access.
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

## Plan

1. Record and commit the start timestamp before substantial work.
2. Build a local prerelease entry that renders representative groups in a
   panel fixture. Verify the complete import graph and pins. Keep test data out of
   the release. Check that loading the cards does not start the app.
3. Connect the explicit party query, refresh and failure states. Exercise
   the publisher page and real proxy using the installed Dashboard tools.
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
