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

With `ENABLE_PRERELEASE_FEATURES=true` at packaging time, a failed or expired
reading finishes the loading dance with a collision. The default package
retains the existing CSS dance. Run `./gradlew :client:testCurrentPairsWidget`
to exercise the prerelease transition in a separate local preview package
under `client/build/preview/current-pairs/` without changing release pins.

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
