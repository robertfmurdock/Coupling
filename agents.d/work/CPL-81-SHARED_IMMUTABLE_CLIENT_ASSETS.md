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

- Server route tests establish both contracts: an unmarked older index keeps
  version-prefixed resource URLs, while a marked index uses `CLIENT_ASSETS_URL`
  for HTML assets and the injected runtime chunk base. Unmarked legacy HTML
  works with no `CLIENT_ASSETS_URL`; marked HTML with missing configuration
  fails clearly instead of pointing at assets that were not published there.
- Publisher verification shows the version prefix contains its immutable
  `index.html`, the shared prefix contains emitted hashed assets, and a repeated
  content key with identical bytes is reused without changing the object.
  Publishing different bytes to that key fails, and a same-version index retry
  with different bytes also fails. Changed content gets a different key while
  the old asset stays available. Failures occur before the new release is
  selected; the previously selected release remains usable.
- The assembled local app loads its entry and a lazy chunk through the shared
  path. A pre-change release still loads its version-prefixed assets after the
  server upgrade. These scenarios cover both sides of the migration boundary.
- After a normal authorized release, inspect one shared object's public response
  and confirm the configured long-lived immutable cache header. Confirm the
  versioned index still selects the intended release. This is a bounded release
  observation, not a prerequisite for local implementation or a request to
  provision infrastructure.
- Run focused checks, then `./gradlew check`; review the complete client, server
  and publisher slice before committing it. No UI or visual change is intended.

## Plan

1. **One cross-boundary implementation slice.** Before tests, state the behavior,
   affected client build/publisher and server route boundaries, the marked-new /
   unmarked-legacy URL contract, the route and publishing scenarios above, and
   expected failures (versioned URLs for new HTML, broken lazy imports, changed
   shared objects being overwritten, or legacy assets being redirected to the
   wrong prefix). Read neighboring server tests and current task patterns.
2. Confirm the meaningful failures at the owning boundaries. Then make the
   smallest implementation: publish the versioned index separately from shared
   hashed assets using create-only writes, attach immutable cache metadata to
   shared assets, identify new-layout HTML, and route only its Vite asset URLs
   and runtime chunk base to required `CLIENT_ASSETS_URL`. Keep legacy
   rewriting and unrelated `CLIENT_URL` consumers intact. Update every existing
   deployment renderer and local configuration with the same shared-root
   contract. Use existing Gradle task conventions; extend the S3 publisher
   narrowly if it can
   own conditional create and conflict verification. Do not add a one-off
   uploader, cache index, cleanup job or new retained test harness.
3. Run focused checks and `./gradlew check`, review tests and production design
   separately, then commit the implementation with its tests. If publisher
   behavior cannot guarantee no overwrite/reuse on content mismatch using the
   existing task patterns, stop before widening the tooling and record the
   smallest concrete decision needed.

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
