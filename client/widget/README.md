# Current Pairs package review

Run `./gradlew :client:testCurrentPairsWidget` from Coupling. It builds
`client/build/widgets/current-pairs/` and checks the renderer and package.
Client releases publish `index.html`, `manifest.json`, `manifest.integrity`, `board.yaml`,
`grants.json` and `security.txt` together under
`https://assets.zegreatrob.com/coupling/<client-version>/widgets/current-pairs/`.
The version in the security statement URL changes the manifest pin on every
release, even when all scripts are identical. Use the board and grant from
one version and review upgrades together. Local output may be newer.

The task checks release pins and runs the package in the Gradle-managed Dashboard Tools
host with the team board layout, synthetic readings and local portraits.
Browser captures go to `client/build/reports/current-pairs/`. The host uses
its normal CDN imports. The fixture replaces the board credentials and
intercepts publisher and widget asset requests locally.

The widget uses Coupling’s loading screen and fits the rotation to the
frame on load, resize and refresh with either value of `ENABLE_PRERELEASE_FEATURES`.
Groups stay together and use a common scale so a smaller roster can use
more space. Very small frames or large rosters can make names hard to read.
The gaps between groups show the Dashboard surface. Boards keep the
original appearance until the operator adopts a new version and grant.

If a reading fails during loading, the same two cards finish their turn
before the collision and landing. A failed refresh starts the dance from
the beginning. Viewers can pause and resume motion. Reduced motion shows
the landing immediately.

## Serving the page

The production server serves the exact reviewed HTML and policy bytes at
`https://coupling.zegreatrob.com/widgets/current-pairs/<client-version>/`
under the filenames `index.html` and `security.txt`. It allows only
`https://dashboard.zegreatrob.com` to verify them and frame the page.
Coupling serves the page with either value of `ENABLE_PRERELEASE_FEATURES`.
The widget loads recovery portraits from the same shared assets as Coupling.
Dashboard still requires its own prerelease flag for request widgets.

We trust the same publisher as the signed-in production application.
Available browser storage may include Auth0 credentials. The widget
does not use them. Dashboard checks one HTML download before navigating
the frame. Review the publisher and the page's network restrictions as
well as the pins. Review the [image disclosure](security.txt) before adoption.
Saved images can use any HTTPS host. Generated avatars and fallback
URLs can share raw player emails or names with third parties.

To stop serving a vulnerable release, add its exact version to
`retiredVersions` in `CurrentPairsPage.kt` and release the server change.
The route sends `no-store`. Shared scripts can remain cached for a year.
To withdraw data access, remove the server grant and revoke the dedicated
Party Secret. Already delivered data can remain visible. Reload boards.

## How the build stays shared

The production Vite invocation emits the page and the dashboard entry
together. The adapter imports Kotlin’s per-file export because importing
the application root also starts the app. Both use the same roster lookup,
group layout, PlayerCard and CardHeader. The widget uses
the same PlayerDetails and PairingSetDetails fragments, domain mapping
and avatar preferences as the regular Current Pairs page.

The [widget](../src/jsMain/kotlin/com/zegreatrob/coupling/client/CurrentPairsWidget.kt)
uses the client's `DataLoader` and a generated `DashboardPairsQuery`.
The [query dispatcher](../src/jsMain/kotlin/com/zegreatrob/coupling/client/DashboardQueryDispatcher.kt)
sends Apollo's serialized request through the Dashboard message port.
This standalone page has no signed-in route, identity token or mutation
dispatcher. A refresh can keep the last reading visible for up to a minute
from the start of its request. Failed reads clear it immediately.

The page keeps its CDN import map. Vite follows the widget’s modules and
collects named and default imports from packages in `cdn.settings.json`.
It emits those bindings from installed packages for the widget. Use named
or default imports for these dependencies so Vite can generate explicit
CommonJS re-exports. The package task pins the final reachable chunks.
Run `:client:testCurrentPairsWidget` to load the result through the HTML
import map and check that every loaded module is pinned.

## Prepare a restricted board

Boards pinned to a prerelease package keep their original origin and
endpoint. To switch to production, review the new manifest and grant
together and use a production party ID and dedicated read-only secret.

1. Verify the HTML and statement at the manifest URLs and every script
   in the HTML import map. Check the exact `page_origin` in the grant.
   Keep the manifest's final newline when copying it. The pin covers it.
2. Copy `board.yaml` and `grants.json` outside the build directory. Replace
   the example schema URL, issuer, client ID, audience and authorized group
   with settings for your restricted dashboard. Set the same explicit party
   ID in both resource fields. Verify that both files use
   `https://coupling.zegreatrob.com/api/graphql`. Never put a bearer in either file.
3. With Dashboard tools 0.43.0 installed, run
   `ENABLE_PRERELEASE_FEATURES=true npx ze-great-dashboard-tools validate --viewer-policy --board-config /path/to/board.yaml`.
   Check membership with the identity provider. Everyone admitted to this
   deployment can submit arbitrary GraphQL requests and inspect the full
   response, including party emails and history. Use a separate deployment
   for a different audience. Never approve public access for this panel.
4. After review, set the dashboard's `APPROVED_VIEWER_POLICY` to the reviewed
   fingerprint and `WIDGET_GRANTS` to the grant array. For hosted dashboards
   set both in the hostname entry. Inject `WIDGET_BEARERS` separately on the
   server as `{"coupling":"REPLACE_WITH_DEDICATED_READ_ONLY_PARTY_SECRET"}`.
   Enable prerelease features on the dashboard. Remove obsolete grants on
   upgrades. Revoke the dedicated secret when retiring the panel.

## Build contributors (preview)

Run `./gradlew :client:packageContributorsWidget` to produce
`client/build/widgets/contributors/`. The module displays player cards
for a build's head commit. Client releases publish the module, its imports,
overlay, security statement, manifest and integrity pin under
`coupling/<version>/widgets/contributors/` in the same bucket as Current
Pairs. The example board and grants stay local. Publication does not
enable a panel or grant access to Coupling.

The manifest targets `https://coupling.zegreatrob.com/widgets/contributors/<version>/`.
The server still needs a public route for those files before board adoption.

Use Dashboard 0.53.3 or later. The dashboard's `ENABLE_PRERELEASE_FEATURES`
flag gates build widgets. The example keeps `contributors: true` and
moves the reported names onto the status with `contributor_display: status`.
Click the status or press Enter on it to read the names.
`detail_placement: beside-status` puts the widget in a second column when
space permits. It can stack below or disappear if the panel is too small.

The example uses a 2×5 panel with `density: compact`. At 1280×720 this
fits two tilted player cards beside status and two short GitHub checks below,
even with a test count and duration in the fixture. In the 44px row,
portraits shrink from 30px to about 27px to fit the tilt. Cards keep
author roles in their accessible names. Taller frames and
text-only credits show those roles above the names.

A 2×4 panel can also work. Tab through the checks to see the second result.
When longer metadata leaves too little space for the first result,
Dashboard can drop the widget. Reported names remain on the status.
Check the actual board with its longest labels and running builds.

Keep placement and density settings out of grants. Before disabling
preview, remove `contributor_display`, `detail_placement` and
`detail_widget` to restore the native panel.

### Verify locally

`./gradlew :client:testCurrentPairsWidget` exercises the packaged manifest
in Dashboard Tools with synthetic data. Two builds share a roster while
only one has image approval. The fixture checks portrait and overlay
decoding, readable names when blocked, changed commits and fallback.
See `client/build/reports/contributors/`. Verify the actual hosting
headers and redirects separately before adoption.

### Prepare a review

- To test another host, override the package base with
  `-PcontributorsWidgetBase=https://widgets.example.org/contributors/`.
  Only `public/` contains files for
  that directory. Serve JavaScript with the module MIME type and allow
  cross-origin reads from the sandbox. Keep the generated board and grants
  for operator review. The party ID is a placeholder.
- Review the [disclosure](contributors.txt), each image origin, redirects
  and the full viewer group. The roster includes player emails for normal
  avatar selection. Saved portraits outside the reviewed origins can be
  blocked. Use a dedicated read-only Party Secret on a restricted board.
  Supply the credential through Dashboard on the server.
- Match the board, panel, workflow, source, party resource, endpoint and
  manifest pin in the example and each grant. The generated grants omit image
  approval. After review, copy the grant’s `integrity` value into
  `images_integrity` on each panel grant approved for portraits. Review
  again whenever the manifest changes. Other panels retain names and roles
  if images fail, even when sharing the roster.
- Keep the roster request identical across panels that should share it.
  The module watches the party roster and makes one contribution request
  per mount when a SHA exists. It uses exact player IDs when available.
  A failed or empty lookup keeps the reported names, with cards for unique
  name matches. A contribution saved later needs a new mount.
