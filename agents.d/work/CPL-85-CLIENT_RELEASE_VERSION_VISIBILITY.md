# CPL-85 — Show the running client release version

**Work card protocol: 2**

## Goal and constraints

A release build of the client carries its real release version, and a curious
user can find which version they are running without developer tools. Today
every published release reports `window.clientVersion = "unknown"`, so client
log records and support conversations cannot tell releases apart.

- Release builds bake in the same version that `:client:uploadToS3` publishes
  under `coupling/<version>/index.html`. Non-release builds (snapshot, blank,
  `0.0.0`, and Gradle's local default `unspecified`) bake in `development`.
  `unknown` stays reserved for the client finding no version at all, so the
  two cases remain distinguishable in logs and in the label.
- The version is an input of the production Vite build, so a cached output
  from a different version is never reused for a release.
- The visible version lives on the About page, as small muted text at the
  bottom of its frame (e.g. `Client 1.1.974`). The About page is where someone
  looking for app details goes, it is reachable from every party page through
  the existing About button, and it keeps working pages unchanged. It reads the
  same `ClientConfig.clientVersion` that client log capture already uses.
- No server, API or deployment-topology change. The server keeps proxying the
  versioned `index.html` unchanged.

### Finding: it never worked

`window.clientVersion` was introduced in 1.1.926 (`398fbe18c`, 2026-11-24, with
recoverable client log history). Every published index from 1.1.926 through
1.1.973 contains `"unknown"` (1.1.971 and 1.1.972 published no index). The
value is passed to Vite through `COUPLING_CLIENT_VERSION`, set by
`tasks.withType<NodeExec>()` in `client/build.gradle.kts`. The production build
task `:client:jsBrowserProductionVite` is kfc's `KotlinViteBuildTask`, not a
`NodeExec`, so the variable never reaches `vite.config.mjs` and its `"unknown"`
fallback is always used. The task is also cacheable (`outputs.cacheIf { true }`)
without the version as an input, which would mask the version even once it is
passed.

## Feature flow

```
Gradle release (rootProject.version, e.g. 1.1.974)
  └─ clientReleaseVersion() (coupling-plugins) → "1.1.974" | "development"
       └─ bundlerEnvironment COUPLING_CLIENT_VERSION → .env.local (VITE_ prefix)
            └─ :client:jsBrowserProductionVite  ← version declared as task input
                 └─ vite.config.mjs → index.html: window.clientVersion = "1.1.974"
                      └─ :client:uploadToS3 → coupling/1.1.974/index.html
                           └─ server index route proxies it unchanged
                                └─ App.kt reads window.clientVersion → ClientConfig.clientVersion
                                     ├─ ClientLogCapture (existing consumer)
                                     └─ subtle version label in the UI (remaining slice)
```

`ClientConfig.clientVersion` holds the real version for release builds; the
remaining slice adds the visible label.

## Acceptance evidence

- A build-level test shows a release version reaching the production
  `index.html`, and that changing the version invalidates the cached Vite
  output. A snapshot build yields the non-release value.
- After the next normal release, `coupling/<version>/index.html` contains
  that version. This replaces the per-release check used for the finding above.
- For the label: component test of the rendered version text, plus visual
  evidence (see [Record Visual Evidence](../context/WORK_CHECKLIST.md#record-visual-evidence)).

## Plan

1. **Show the version on the About page.** Add the muted version line at the
   bottom of the About frame. Design review at desktop and mobile widths, with
   a release-length version and `development`.

## Execution log

- Opened from a release investigation: production reports `"unknown"` for
  every release since 1.1.926; root cause above.
- The maintainer confirmed the About page placement and the `development`
  value for non-release builds (with `unknown` reserved for a missing version).
  Both slices are ready to start; no open decisions remain.
- Slice 1 landed: release builds bake in the release version. The value
  reaches Vite through kfc's `bundlerEnvironment` (written to `.env.local` by
  `jsBrowserProductionVitePrepare`, read as `VITE_COUPLING_CLIENT_VERSION`),
  and `jsBrowserProductionVite` declares it as an input. The version mapping
  is unit tested in `ClientReleaseVersionTest`. Build-level evidence was a
  manual run rather than an automated test: the local build produced
  `"development"`, `-Pversion=1.1.999` re-ran Vite and produced `"1.1.999"`,
  and switching back restored the `"development"` output `FROM-CACHE`. The
  published-index check after the next release remains open.
