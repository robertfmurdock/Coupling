# CPL-76 — Investigate cross-release client asset reuse

**Work card protocol: 2**

## Goal and constraints

Find out whether Coupling can get more use out of the static client assets it
already publishes. An image that stays the same across two releases should
ideally download once for a returning browser and occupy space once in S3.
Measure those benefits independently. The simplest worthwhile change might
deliver one or both.

Preserve what works about immutable releases. Each client version must keep
loading the exact assets it shipped with, including after a newer release goes
live or a rollback occurs. A changed asset must load correctly for the release
that references it.

## Feature Flow

Today, [the client build and publisher](../../client/build.gradle.kts) put each
release in its own S3 prefix. [The server](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/IndexRoute.kt)
serves the selected client version, and the browser requests its assets.

The recommended first implementation keeps release selection and `index.html`
versioned, while the build writes content-hashed assets to a shared prefix and
the server rewrites asset URLs to that prefix. Old release prefixes remain
available for existing HTML and rollback; the new prefix is retained for every
release that references it.

Investigate what can be shared at two points in that flow. When the publisher
encounters an unchanged asset, can it reuse an existing S3 object? When a browser
that loaded release A opens release B, can it reuse the cached response for that
asset? The investigation ends at a recommendation for the owner.

## Findings and recommendation

The three consecutive published releases `1.1.960`, `1.1.961` and `1.1.962`
were compared using S3 object keys, sizes and ETags on 2026-12-03. Their prefixes
contained 34,985,447, 35,891,427 and 36,030,725 bytes respectively. Across the
three releases, 106,907,599 bytes were stored. Matching relative asset paths and
ETags identify 66,631,342 bytes across distinct relative-key/ETag pairs, so a
single shared object path could have avoided 40,276,257 bytes (37.7%) in this
sample. Each adjacent release repeated about 20.1 MB (56–58% of its prior
release's bytes). This is a historical comparison, not storage that a future
change can reclaim automatically; old version prefixes must remain intact for
old HTML and rollback behavior.

Most repeated bytes are not the main application code: between `1.1.961` and
`1.1.962`, 34 Apple startup images account for 12.5 MB, other images account
for 3.4 MB, and the unchanged logo SVG accounts for 4.0 MB. The prior release
contained 13.2 MB of source maps, of which only 650 bytes matched. A normal
browser session does not request source maps. Although 72 of 170 non-map assets
were unchanged (20.1 MB), only a 115-byte JavaScript file matched; the main
entry bundle has a different content-hashed name in each release. Under the
current URLs, a browser saves zero requests and zero transfer across these
release transitions because even unchanged files have a new version-prefixed
URL. With a shared path, 72 requests and 20.1 MB is the upper bound if the
browser had already fetched every matching non-map asset. A normal session's
saving depends on which images and lazy chunks it actually fetched.

The publisher syncs each full Vite output to
`s3://assets.zegreatrob.com/coupling/<version>`. The page entry point and all
hashed assets therefore get different URLs across releases, even when their
relative asset name and bytes match. A browser cannot reuse release A's response
for release B at those different URLs. S3 HEAD responses and a public CDN HEAD
response for a JavaScript asset had no `Cache-Control` header. A repeated
request to that same public URL changed from `Miss from cloudfront` to `Hit from
cloudfront` with `Age: 4`; this is edge-cache reuse and does not reduce the
browser's transfer for a new versioned URL. The response does not establish a
browser's heuristic freshness behavior. Browser-cache behavior for revisiting
the same versioned URL was not measured; the cross-release URL difference alone
means those cached responses cannot be direct hits for another release. With a
shared path and explicit immutable freshness, a previously fetched identical
asset can be a direct browser-cache hit. A stale shared response may still need
a request and revalidation; no such savings are included in the estimate.

**Recommendation:** the measured storage reduction is large enough to justify a
small shared-path implementation. Keep each release's `index.html`
and release selection versioned, and have it reference immutable assets under a
shared prefix. Publish each hashed asset once and retain it while any release
may reference it. Add explicit long-lived immutable caching only to those
content-hashed objects; keep HTML revalidatable. This can enable direct browser
cache reuse for the subset already fetched. Do not count the full 20.1 MB as
browser savings without a representative navigation trace. The first
implementation should cover asset upload and server URL rewriting together,
then verify a fresh release, rollback to an older release, and browser reuse
for one identical asset. Keep existing versioned paths readable so old releases
remain safe.

Keeping the current layout has no migration risk and preserves immutable release
prefixes, but repeats roughly 20 MB per adjacent release in this sample.
Copying unchanged files into each new version prefix does not save S3 storage or
provide browser reuse. Start sharing at a new release boundary: leave all
existing version prefixes available, publish that release's content-hashed
assets once under the shared prefix, and point its versioned HTML there. The
shared objects then serve subsequent releases; do not rewrite or delete old
prefixes as part of this first implementation.

## Acceptance evidence

- [x] Estimate how much static asset content repeats across representative releases
  and how much future S3 storage could be avoided. Use available release
  artifacts or build outputs and identify the sample.
- [x] Estimate what a returning browser could save in requests and transferred
  bytes. Distinguish reuse directly from cache from reuse after a network
  revalidation.
- [x] Present the viable approaches, including keeping the current setup, with
  enough evidence to compare expected gains, publishing complexity, and safety
  for older releases. Recommend whether the opportunity is worth pursuing and
  what a first implementation would cover.

## Plan

Investigation complete. The release sample, browser URL/cache behavior and
alternatives are recorded above. The implementation follow-up is
[CPL-81](../work/CPL-81-SHARED_IMMUTABLE_CLIENT_ASSETS.md), which preserves
versioned release HTML and requires create-only asset publication.

## Execution Log

- Confirmed that the publisher uses a separate S3 prefix per client version.
  The amount of repeated content and the potential browser savings are open
  questions.
- Compared S3 objects for three consecutive published releases. Exact relative
  path and ETag matches show a 37.7% storage reduction opportunity in this
  sample. Repeated bytes are concentrated in images; the main JS entry differs
  across releases.
- Confirmed that public asset responses have no explicit `Cache-Control` header
  and CloudFront serves a repeated same-URL request from its edge cache. Different
  versioned URLs still require a new browser transfer. Recommended a shared
  content-hashed asset path as a bounded storage optimization, with browser
  savings treated as conditional on actual asset use.
- CPL-81 now owns the implementation outcome and makes create-only publication
  an explicit requirement so a new deployment cannot replace bytes at a
  previously published URL.
