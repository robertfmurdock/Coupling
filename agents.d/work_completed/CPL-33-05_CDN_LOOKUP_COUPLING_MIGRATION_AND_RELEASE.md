# CPL-33 — Coupling's client build uses the public cdn-lookup CLI

**Work card protocol: 3**

## Time

**Revised remaining-work estimate (2026-12-08; low confidence): 4 hours.** This
is a current estimate, not an initial estimate. Remaining required scope is
migrating the client to the public contract and removing the last compatibility
transport. The optional npm packaging and publication work is excluded and would
need a separate estimate plus an authorization and publication wait. This is a
low-confidence cross-layer estimate; CPL-98’s short build-wiring slice is a
lower-scope comparison. The earlier remaining-work range is preserved in Git
history.

See the [timing evidence](../research/work-card-timing-retrospective.md); the
available intervals are not calibrated forecasts.

**Revised remaining-work estimate (2026-12-11; low confidence): 1 day.** This
now includes package readiness, non-publishing release wiring, documentation,
and writing the publication follow-up. Actual publication and any registry or
maintainer wait are excluded. The largest uncertainty is the packaging and
publication wiring still needed; the earlier 4-hour estimate covered migration
and compatibility removal only.

**Started:** 2026-12-11 15:55 EST.
**Completed:** approximately 16:02 EST on 2026-12-11, based on the local
closeout on `master`.
**Elapsed:** approximately 7 minutes.
**Focused:** approximately 6 minutes, excluding unattended build waits.

## Goal and constraints

Make the client's `lookupCdnUrls` task invoke the public `cdn-lookup` command
contract that [CPL-32](../work_completed/CPL-32-04_CDN_LOOKUP_PUBLIC_CLI_UX.md)
delivered. Then remove the hidden compatibility input that only the client
uses. This leaves one canonical command path, and Coupling's own build
exercises the public interface. Prepare the package, release wiring and
documentation for an npm release, then write a separate publication follow-up.
This card ends before publishing the package.

- This card migrates the invocation, not the implementation. The client consumes
  the existing command and lookup engine.
- Preserve the generated `client/build/cdn/cdn.json` URLs and everything that
  depends on them: profiles, dependencies, externals, Vite globals and import
  map, serve-mode substitution, and the copy to test output.
- Remove a compatibility entry point only after reference discovery shows
  that its last consumer has moved.
- Keep module-specific packaging automation in `scripts:cdn-lookup`. Use lazy,
  configuration-cache-compatible Gradle APIs. Follow Coupling CLI patterns for
  package metadata and publication.
- Publishing to npm and the decision to do so belong to the follow-up and
  require maintainer authorization.

## Feature flow

```text
client/vite/cdn.settings.json   (profiles + imports with global/profile)
  → :client:lookupCdnUrls  (CacheableNodeExec in the client's npm project dir)
      --config <absolute settings path> <imports…> → {"urls": {…}}
  → client/build/cdn/cdn.json
  → vite.config.mjs generateCdnInformation (VITE_CDN_JSON_PATH)
      → import map + globals for externals in production and serve builds

release-ready npm artifact + verified non-publishing wiring + documentation
  → publication follow-up card  [CPL-33 ends]
  → maintainer decision and npm publication  [future work]
```

- **Command owner.** [`CdnLookupCommand`](../../scripts/cdn-lookup/src/jsMain/kotlin/com/zegreatrob/coupling/cdnLookup/Main.kt)
  accepts a config path and import names. [Vite](../../client/vite/vite.config.mjs)
  reads the URLs from the public JSON envelope.
- **Caller.** [`lookupCdnUrls`](../../client/build.gradle.kts#L142) runs in the
  client's npm project directory so that package resolution sees the client's
  installed versions. A config path passed from Gradle must therefore be
  absolute.

## Acceptance evidence

- The generated `cdn.json` URL set is the same before and after the migration for the
  same installed dependencies. Compare a captured copy from the current
  invocation. The production Vite build still succeeds and emits the same
  import map entries.
- After compatibility removal, `--lookup-config-base64` and `usesCompatibilityOutput` are
  gone from source, and reference discovery finds no remaining consumer
  outside archived cards. `./gradlew :scripts:cdn-lookup:check` and
  `./gradlew check` pass.
- The pack verification fails on missing or unintended
  files, an isolated install runs the packed binary, a release-version and
  publication dry run publishes nothing, and the documented commands work
  against the packed artifact.
- A separate follow-up card captures the publication decision, authorization,
  remaining release steps and evidence needed to establish publication.

## Outcome and follow-up

The client uses the public CLI and the package is ready for a separately
authorized first release. [CPL-121](../work/CPL-121-PUBLISH_CDN_LOOKUP_TO_NPM.md)
owns that release and registry verification.

## Closeout review

```text
Client build → public CLI → Vite import map
Gradle check → staged package → npm tarball → isolated consumer
Explicit publication dry run ────────────────┘ → npm preview
```

- The existing [client Gradle task](../../client/build.gradle.kts) passes the
  settings path and imports to the existing CLI. [Vite](../../client/vite/vite.config.mjs)
  reads the public envelope and emits an import map with all 21 baseline URLs.
  The compiled command rejects the retired option.
- The [package build](../../scripts/cdn-lookup/build.gradle.kts) stages the
  runtime and README separately from the client executable. It reuses
  `NpmPackTask` for the version check and passes one archive to the installed
  consumer and explicit publication tasks. The normal Coupling release has no
  dependency on this package's publish task.
- The [packed consumer check](../../scripts/cdn-lookup/src/packedTest/js/packed-executable-smoke-test.mjs)
  checks archive contents and exercises version, help and configured lookup
  after a fresh install. Removing the README or adding an unexpected file
  failed before installation. The npm dry run identified version `1.2.3`
  with public access and included the README.
- Whole-change review traced artifact inputs and task dependencies, checked the
  config and URL handoffs, and reviewed the smoke assertions separately.
  Packaging owns its staging directory so its README cannot overlap Gradle's
  client-consumed output. Registry access and the live install belong to CPL-121.

## Execution Log

- Opened as the fifth card in the CDN lookup series after
  [CPL-29](../work_completed/CPL-29-01_CDN_LOOKUP_STANDALONE_WALKING_SKELETON.md)–CPL-32
  delivered the standalone, provider-bounded public CLI. Nothing on this card
  had started.
- 2026-12-07 — Restructured to work card protocol 3. Recorded the observed
  config and output shapes, the client's working-directory constraint, the
  existing pack and smoke-test tasks, and the open publish decision. No scope
  change.
- 2026-12-11 — Owner decided CPL-33 will deliver publication readiness and
  finish by writing a separate publication card; the publish decision and
  actual npm publication move to that follow-up.
- 2026-12-11 — Migrated the client to the public CLI. All 21 generated URLs
  and production import map entries matched the previous build. Removed the
  hidden compatibility transport after the client moved.
- 2026-12-11 — The release-version probe exposed a manifest stuck at
  `0.0.0`. The package manifest now takes its version explicitly, and the
  isolated consumer verified the manifest and executable agreed on `1.2.3`.
  The release preview exercised public scope without uploading the artifact.
  Opened CPL-121 for the first publication.
