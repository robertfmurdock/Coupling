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
                                     └─ AboutPage → aboutPageContent(clientVersion) (client/components) → "Client 1.1.974"
```

`aboutPageContent` shows the label only when given a version, so the demo,
which reuses that frame, stays unchanged.

## Acceptance evidence

- A build-level test shows a release version reaching the production
  `index.html`, and that changing the version invalidates the cached Vite
  output. A snapshot build yields the non-release value.
- After the next normal release, `coupling/<version>/index.html` contains
  that version. This replaces the per-release check used for the finding above.
- For the label: component test of the rendered version text, plus visual
  evidence (see [Record Visual Evidence](../context/TESTING_BROWSER.md#record-visual-evidence)).

**Visual evidence:** [#3501](https://github.com/robertfmurdock/Coupling/issues/3501)

## Outcome

Release builds carry their release version: 1.1.974 is the first published
`coupling/<version>/index.html` declaring its own version (1.1.973 declared
`"unknown"`), and the live site serves it. Non-release builds declare
`development`. `jsBrowserProductionVite` fails if its built index lacks the
expected version, so the original regression cannot ship silently. The About
page shows `Client <version>` at the bottom of its frame.

`:client:uploadToS3` publishes only when `isClientRelease` holds, under the
same `clientReleaseVersion` the build bakes in, so non-release builds such as
`0.0.0` or `unspecified` can no longer publish.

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
- Slice 2 landed: the About page shows `Client <version>` in the frame's
  border color (6.9:1 on `floralwhite`) below the player cards.
  `AboutPageTest` covers the version reaching the label from `ClientConfig`,
  placement, normal-text contrast and the demo's absent label. A new `about-page` capture fixture records the evidence;
  design review at 1280x900 and 390x844 with `1.1.974` and `development`
  found no layout issues. Modern Web Guidance was unavailable in this session
  (the lookup was blocked by the agent's permission policy); WCAG 1.4.3
  contrast guided the color choice instead.
- Test review added the `AboutPage` wiring scenario (removing the
  `clientVersion` hand-off now fails it) and made the `about-page` fixture
  fail when the version line is missing, confirmed by a capture with the
  hand-off removed.
- `jsBrowserProductionVite` now fails when its built `index.html` does not
  declare the expected `window.clientVersion`, closing the build-level
  acceptance gap from slice 1. Reverting `vite.config.mjs` to the old
  environment variable fails the build. Cached outputs skip the check, which
  is safe because the version is part of the cache key.
- Moved `aboutPageContent` into `client/components`: it is assembled from
  components, and its DOM-only contracts (label text and order, the absent
  label, back-link structure and keyboard navigation) were held in the browser
  suite only because the component lived in `client`. Those now run in
  `AboutPageContentTest` under jsdom; `AboutPageTest` in the browser suite
  keeps geometry, computed contrast and the `AboutPage` config hand-off.
- Closed: release 1.1.974 (built from the final CPL-85 commit) published an
  index declaring `"1.1.974"`, and the live site serves that value.
- Afterward: `:client:uploadToS3` used its own SNAPSHOT/blank test, which
  would have published `0.0.0` or `unspecified` builds. It now uses
  `isClientRelease` and publishes under `clientReleaseVersion`.
- Afterward: removed the redundant `outputs.cacheIf { true }` from
  `jsBrowserProductionVite`; kfc's `KotlinViteBuildTask` is already
  `@CacheableTask`, and a repeated version still restores `FROM-CACHE`.
