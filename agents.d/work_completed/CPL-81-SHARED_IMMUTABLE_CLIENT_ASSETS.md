# CPL-81 — Share immutable client assets across releases

**Work card protocol: 2**

## Goal and constraints

Reuse Vite's content-hashed client assets across future releases while keeping
each release's `index.html` and release selection versioned. Identical bytes
keep one stable URL and one S3 object; changed bytes get a new URL. The change
must preserve the immutable-release contract: already published HTML and assets
remain available and continue loading their original content, including when
rolling back to a release published before this change.

The measured opportunity and recommendation are in
[CPL-76](../work_completed/CPL-76-CLIENT_ASSET_REUSE_INVESTIGATION.md). Its
three-release sample found about 20 MB of repeated assets per adjacent release.
That is potential future storage avoided, not a reason to rewrite or delete
existing release prefixes. Browser transfer savings depend on which assets a
person has already loaded.

## Feature flow

```text
ReleaseVersion
  -> :client:jsBrowserProductionVite
     -> versioned index.html + Vite content-hashed assets
  -> publish versioned index.html to coupling/<version>/index.html
  -> publish shared assets once to coupling/shared/assets/<hashed-file>

GET /
  -> IndexRoute fetches the selected version's index.html from CLIENT_URL
  -> new-layout marker selects CLIENT_ASSETS_URL for /assets URLs and
     window.webpackPublicPath (including lazy chunks)
  -> browser loads immutable shared assets

Legacy index.html without the marker
  -> IndexRoute keeps rewriting /assets and webpackPublicPath to CLIENT_URL
  -> old version-prefixed assets remain available for rollback
```

`CLIENT_URL` continues to identify the selected release and its HTML.
`CLIENT_ASSETS_URL` identifies the stable shared asset root. It is one ordinary
configuration value with the same meaning in every deployment. Marked new-layout
HTML requires it; if it is missing, fail clearly before returning a broken page.
Unmarked legacy HTML continues using `CLIENT_URL` and works with existing
configuration. Keep server-generated links such as the Discord image URL on
`CLIENT_URL`; this card changes the Vite `assets/` contract only.

Vite already emits content-hashed names under `assets/`, and its runtime chunk
URL uses `window.webpackPublicPath`. The new index needs a durable marker so the
server can distinguish shared-layout HTML from pre-change HTML. Published
objects are write-once: a repeated deployment with identical bytes reuses the
object; different bytes at the same URL fail publication. Apply this to both
shared assets and a versioned `index.html`, so retrying a release cannot silently
change what its version URL means. Upload and verify assets before publishing
the index or selecting the release. A conflict may leave unused new objects,
but must leave the currently selected release working. Never delete prior
assets or version prefixes as part of publication. The existing `S3SyncTask`
uses `aws s3 sync`; do not assume its ordinary overwrite behavior satisfies this
write-once contract.

## Acceptance evidence

- [x] Server route tests establish both contracts: an unmarked older index keeps
  version-prefixed resource URLs, while a marked index uses `CLIENT_ASSETS_URL`
  for HTML assets and the injected runtime chunk base. Unmarked legacy HTML
  works with no `CLIENT_ASSETS_URL`; marked HTML with missing configuration
  fails clearly instead of pointing at assets that were not published there.
- [x] Publisher verification shows the version prefix contains its immutable
  `index.html`, the shared prefix contains emitted hashed assets, and a repeated
  content key with identical bytes is reused without changing the object.
  Publishing different bytes to that key fails, and a same-version index retry
  with different bytes also fails. Changed content gets a different key while
  the old asset stays available. Failures occur before the new release is
  selected; the previously selected release remains usable.
- [x] The assembled local app loads its entry and a lazy chunk through the shared
  path. A pre-change release still loads its version-prefixed assets after the
  server upgrade. These scenarios cover both sides of the migration boundary.
- [x] After a normal authorized release, inspect one shared object's public response
  and confirm the configured long-lived immutable cache header. Confirm the
  versioned index still selects the intended release. Release `1.1.969` served
  the shared entry and runtime base; the entry and a lazy chunk returned HTTP 200
  with `public, max-age=31536000, immutable`.
- [x] Run focused checks, then `./gradlew check`; review the complete client, server
  and publisher slice before committing it. No UI or visual change is intended.
- [x] AWS enforces create-only writes and denies deletes across `coupling/*`,
  including legacy versioned release files. The current CloudFront read grant is
  preserved. AWS accepted the policy and its readback showed all three deny
  statements. No S3 object writes were used as tests.

## Plan

Complete. Shared content-hashed assets are served from the immutable prefix,
release HTML stays versioned, legacy release assets remain available, and the
bucket policy protects all `coupling/*` objects. The production bundle/startup
tradeoff review is tracked separately in
[CPL-84](CPL-84-CLIENT_BUNDLE_STARTUP_AND_CACHE_REVIEW.md).

Each release using the new layout is independently useful: it serves its own
HTML and can share existing immutable objects, while a rollback to a legacy
release continues using its untouched version prefix. Pushing or publishing
requires separate user authorization.

## Execution log

- Created from CPL-76's measured storage and cache investigation. The design
  preserves versioned HTML and old asset prefixes; new HTML opts into the shared
  asset root, while old HTML follows the existing versioned path.
- Added the release-safety invariant: publishing is create-only for shared
  assets and versioned HTML. Matching content is reused; a conflicting write
  fails before release selection changes, and existing assets are never deleted.
- Initial boundary investigation: the client currently publishes with
  `S3SyncTask`, which calls `aws s3 sync` and does not enforce create-only
  writes. The installed AWS CLI exposes `PutObject`'s `IfNoneMatch` option;
  conditional creation and byte-for-byte conflict verification still need to be
  designed and tested at the publisher boundary. CloudFormation deployment
  depends on the client upload, while the separate Serverless deployment uses
  ordering plus the release task; verify failure propagation for both paths.
  Local Caddy serves the production build directly at `static.localhost`, so
  local configuration must map the shared asset root to that existing output.
- A first Gradle TestKit publisher fixture did not isolate the AWS executable:
  the reused daemon resolved the real CLI despite the fixture's `PATH`, and the
  attempted S3 listing was denied. The test was removed rather than treating
  that setup failure as evidence. The next test needs a controllable command
  boundary and must demonstrate the conflict against the actual publisher;
  no meaningful red test or implementation has been established yet.
- The owner confirmed tests must not require S3 write access. A local executable
  substitute is now supplied explicitly to a client-specific publisher prototype.
  The old sync task overwrote a conflicting version index in the isolated red
  scenario; the prototype's conditional put and byte comparison preserve it.
  This prototype is not wired to release and is incomplete: cover shared assets,
  identical reuse, error handling, metadata, and ordering before integrating it;
  then implement the route, build marker, configuration, and migration evidence.
  Real S3 behavior and the public cache header remain release observations.
- Implemented the marked layout, shared-root configuration, and conditional
  client publisher. The local substitute covers reuse and conflicts without S3
  access. The assembled local index used `/shared/assets` for its entry and
  runtime base, and its entry and a referenced lazy chunk returned successfully.
  With the upgraded server pointed at the public pre-change release `1.1.962`
  and no shared-root configuration, its index and version-prefixed entry also
  returned successfully. The actual public cache header remains to be observed
  after an authorized release.
- Reviewed the local S3 substitute against a missing conditional-write header;
  removing that header made the conflict scenario fail, and it was restored.
- Removed the unpushed implementation commit at the owner's request. The
  revised publisher uses `aws s3 sync --no-overwrite` with SHA-256 and verifies
  stored checksums before publishing the index. Existing multipart objects
  with composite checksums require byte comparison. The CLI's upstream tests
  show conditional writes for single-part and multipart upload completion;
  bucket policy and real deployment verification remain outstanding. The CLI
  requires version 2.33.0 or newer for `--no-overwrite`; the local installation
  is 2.43.2 and the published Ubuntu 22.04 runner image lists 2.42.5.
- Rechecked AWS ownership before considering a push: the current bucket policy
  allows the existing CloudFront distribution to read objects, and the
  `CouplingDeployS3` role can read/write objects but cannot update the bucket
  policy. A push to `master` runs `check release`, so publishing the new layout
  before installing the scoped conditional-write and delete-denial statements
  would leave those protections unenforced at the bucket boundary. No AWS
  policy or object was changed. Keep deployment blocked until policy ownership
  and the required IAM permission are resolved.
- The owner pushed commit `679bc13f0`; workflow
  [47416295396](https://github.com/robertfmurdock/Coupling/actions/runs/47416295396)
  completed its Build job successfully. Production selected version `1.1.969`;
  the app route emitted the shared asset root and marker, and the entry and a
  lazy chunk both returned HTTP 200 with the immutable cache header. The entry
  also returned `Hit from cloudfront` on the follow-up read.
- The owner installed the bucket policy through CloudShell and widened its
  three deny statements to `arn:aws:s3:::assets.zegreatrob.com/coupling/*`.
  Readback confirms CloudFront's existing `GetObject` statement remains and the
  protected paths now include legacy rollback assets and indexes, while the
  separate `coupling-cli/` prefix is outside the deny resources. AWS has
  accepted the policy. A later normal deployment will exercise the publisher
  against this enforcement; no write attempt was made solely for testing.
- Completed whole-card review. The remaining optimization question about entry
  chunk size, startup responsiveness and warm-cache reuse moved to CPL-84.
