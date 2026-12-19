# Current Pairs package review

Run `./gradlew :client:testCurrentPairsWidget` from Coupling. It builds
`client/build/current-pairs/` and checks the module and package. This is a local
preview. The asset URLs are publication targets and may not serve these bytes yet.

## Prepare a restricted board

1. Review the generated JavaScript, security statement and `manifest.json`.
   Verify the files at the two manifest URLs before granting access.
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
