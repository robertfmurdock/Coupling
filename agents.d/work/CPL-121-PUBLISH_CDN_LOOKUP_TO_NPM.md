# CPL-121 — Publish the first cdn-lookup release to npm

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-11; low confidence):** 2 hours. This covers
candidate preparation, the first publish and a clean consumer check. Waits for
the maintainer's decision, npm organization access and registry availability
are additional. CPL-68 verified an existing package; first publication has
different access requirements.

## Goal and constraints

Make `@continuous-excellence/cdn-lookup` installable from the npm registry.
[CPL-33](../work_completed/CPL-33-05_CDN_LOOKUP_COUPLING_MIGRATION_AND_RELEASE.md)
delivered a verified tarball, explicit publish tasks and [usage documentation](../../scripts/cdn-lookup/README.md).
The maintainer still needs to decide whether to publish and authorize the
specific release. Confirm the npm scope, publishing access and first version
with the maintainer before running a live publication.

## Feature flow

```text
approved release version → verified tarball → explicit publishCdnLookup task
  → npm registry → clean npm install → cdn-lookup resolves a pinned URL
```

## Acceptance evidence

- npm reports the approved version of the scoped package and its distribution
  integrity matches the verified tarball.
- A fresh npm project installs the exact version from the registry. The binary
  reports that version and resolves a fixture dependency to its pinned URL.

## Plan

1. Record and commit the start timestamp before substantial work.
2. Confirm the proposed version and package scope are available. Build the
   candidate with `./gradlew :scripts:cdn-lookup:dryRunCdnLookupPublication -Pversion=<version>`
   and present the verified candidate for the maintainer's decision.
3. After approval, run `./gradlew :scripts:cdn-lookup:publishCdnLookup -Pversion=<version>`
   with authorized npm access. Verify the registry metadata and install the
   published version in an isolated npm project.
4. Record the release and consumer evidence.

## Execution Log

- 2026-12-11 — Opened from CPL-33 after the packaged executable and scoped
  publication dry run were verified.
