# Current Pairs package review

Run `./gradlew :client:testCurrentPairsWidget` from Coupling. It builds
`client/build/widgets/current-pairs/` and checks the module and package.
Client releases publish `manifest.json`, `manifest.integrity`, `board.yaml`,
`grants.json` and `security.txt` together under
`https://assets.zegreatrob.com/coupling/<client-version>/widgets/current-pairs/`.
The version in the security statement URL changes the manifest pin on every
release, even when all scripts are identical. Use the board and grant from
one version and review upgrades together. Local output may be newer.

The page and widget use the same hashed JavaScript URLs under
`https://assets.zegreatrob.com/coupling/shared/assets/`. Before installation
verify JavaScript MIME, credential-free wildcard CORS (including requests
from the null origin), and `Referrer-Policy: no-referrer` on the CDN.
Check CORS on 200 and 304 responses. The security statement uses
`no-store` and the other metadata uses `no-cache`.

We deliberately keep the client's one-year immutable caching for scripts.
This departs from the dashboard recommendation to revalidate code. Removing
a script from the CDN cannot recall cached copies. To withdraw access,
remove the server grant and revoke the dedicated Party Secret. Already
delivered data can remain visible. Reload open boards after changes.

## How the build stays shared

The production Vite invocation emits the page and the dashboard entry
together. The adapter imports Kotlin’s per-file export because importing
the application root also starts the app. Both use the same roster lookup,
group layout, PlayerCard and CardHeader. The widget supplies the portrait
slot to avoid app-only assets and email-based requests.

The page keeps its CDN import map. Vite follows the widget’s modules and
collects named and default imports from packages in `cdn.settings.json`.
It emits those bindings from installed packages for the sandbox. Use named
or default imports for these dependencies so Vite can generate explicit
CommonJS re-exports. The package task pins the final reachable chunks.
Run `:client:testCurrentPairsWidget` to load the result through the manifest
mappings and check that every loaded module is pinned.

## Prepare a restricted board

1. Review the generated JavaScript, security statement and `manifest.json`.
   Verify the entry, every import and the security statement at their
   manifest URLs before granting access.
   The browser needs cross-origin access and JavaScript MIME for the module.
   Configure no-referrer on code responses. Keep the final newline when
   copying the manifest. The pin in `manifest.integrity` covers that newline.
2. Copy `board.yaml` and `grants.json` outside the build directory. Replace
   the example schema URL, issuer, client ID, audience and authorized group
   with settings for your restricted dashboard. Set the same explicit party
   ID in both resource fields. Check the exact prerelease GraphQL endpoint
   in both files. Never put a bearer in either file.
3. From the dashboard checkout, run
   `ENABLE_PRERELEASE_FEATURES=true node packages/core/dist/cli.js validate --viewer-policy --board-config /path/to/board.yaml`.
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
5. Start with initials. To allow GitHub avatars, review the image disclosure
   and copy the grant's manifest pin into an additional `images_integrity`
   field on that grant. Reconsider on every upgrade. Omit the field to
   withhold or withdraw permission. Restart all replicas and reload every
   open board after permission changes.
