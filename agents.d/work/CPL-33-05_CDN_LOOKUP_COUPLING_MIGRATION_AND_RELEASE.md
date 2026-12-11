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
      today:  Jackson re-wraps settings → base64 → hidden --lookup-config-base64
              → compatibility output: bare {import: url} map
      target: --config <absolute settings path> <imports…>
              → public output
  → client/build/cdn/cdn.json
  → vite.config.mjs generateCdnInformation (VITE_CDN_JSON_PATH)
      → import map + globals for externals in production and serve builds

release-ready npm artifact + verified non-publishing wiring + documentation
  → publication follow-up card  [CPL-33 ends]
  → maintainer decision and npm publication  [future work]
```

- **Command owner.** [`CdnLookupCommand`](../../scripts/cdn-lookup/src/jsMain/kotlin/com/zegreatrob/coupling/cdnLookup/Main.kt)
  accepts `--config` (default `.cdn-lookup.json`), `--provider`, `--output json`,
  and library arguments. The hidden `--lookup-config-base64` decodes into the
  same `CdnLookupConfig`, but it also switches the output to the bare URL map
  (`usesCompatibilityOutput`).
- **Shape gap.** `cdn.settings.json` already matches the public
  `CdnLookupConfig` schema (`profiles`, and `imports` with `global`, `profile`,
  `query`), so no re-wrapping is needed. The public `json` output is
  `{"urls": {…}}`. [`vite.config.mjs`](../../client/vite/vite.config.mjs#L31)
  reads the bare map. The client migration must make one side match the other.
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

## Plan

1. Record and commit the start timestamp before substantial work.
2. **Client invokes the public contract.** Capture the current `cdn.json`.
   Change `lookupCdnUrls` to pass `--config` with the settings file's absolute
   path, and drop the Jackson and base64 code from the build script. Close the
   output-shape gap. Prefer having Vite read `urls` from the public JSON. Add a
   public output format only if a real consumer needs the bare map. Verify the
   capture matches, then run production Vite.
3. **Remove the compatibility transport.** Delete the hidden option, its base64
   decode, and the compatibility output branch from `CdnLookupCommand`, along
   with any tests that exist only for them. Confirm no references remain.
4. **Release-ready package contents.** Build on the existing
   `cdnLookupNpmPack` and `packedExecutableSmokeTest` tasks in
   [`scripts/cdn-lookup/build.gradle.kts`](../../scripts/cdn-lookup/build.gradle.kts).
   Make the pack check fail on missing or unintended files. Complete the
   metadata and runtime dependencies.
5. **Publication wiring.** Add scoped publication following
   Coupling CLI patterns, with a non-publishing verification of version and
   task wiring.
6. **Documentation.** Cover install, usage, config, output,
   providers, errors, and adding a provider. Verify it against the packed
   artifact.
7. **Write the publication follow-up.** Create a separate work card with the
   maintainer's publish decision and authorization, the concrete release steps,
   and the evidence needed to verify the published package. Carry forward any
   outstanding findings from the readiness work.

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
