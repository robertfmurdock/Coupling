# CPL-85 — Show the running client release version

**Work card protocol: 2**

## Goal and constraints

A release build of the client carries its real release version, and a curious
user can find which version they are running without developer tools. Today
every published release reports `window.clientVersion = "unknown"`, so client
log records and support conversations cannot tell releases apart.

- Release builds bake in the same version that `:client:uploadToS3` publishes
  under `coupling/<version>/index.html`. Snapshot and local builds keep a clear
  non-release value; they must not claim a release version.
- The version is an input of the production Vite build, so a cached output
  from a different version is never reused for a release.
- The visible version is subtle: discoverable by someone who looks for it,
  not competing with page content. It reads the same `ClientConfig.clientVersion`
  that client log capture already uses.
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
  └─ :client:jsBrowserProductionVite  ← version declared as task input
       └─ vite.config.mjs → index.html: window.clientVersion = "1.1.974"
            └─ :client:uploadToS3 → coupling/1.1.974/index.html
                 └─ server index route proxies it unchanged
                      └─ App.kt reads window.clientVersion → ClientConfig.clientVersion
                           ├─ ClientLogCapture (existing consumer)
                           └─ subtle version label in the UI (slice 2)
```

Slice 1 ends at `ClientConfig.clientVersion` holding the real version; slice 2
adds the visible label.

## Acceptance evidence

- A build-level test shows a release version reaching the production
  `index.html`, and that changing the version invalidates the cached Vite
  output. A snapshot build yields the non-release value.
- After the next normal release, `coupling/<version>/index.html` contains
  that version. This replaces the per-release check used for the finding above.
- For the label: component test of the rendered version text, plus visual
  evidence (see [Record Visual Evidence](../context/WORK_CHECKLIST.md#record-visual-evidence)).

## Plan

1. **Bake the release version into the production build.** Deliver
   `clientReleaseVersion` to `jsBrowserProductionVite` (and the dev server
   for consistency) through a mechanism `KotlinViteBuildTask` honors, and
   declare it as a task input. Independently useful: client log records start
   carrying the real version.
2. **Show the version subtly.** Decision needed with the maintainer before
   tests: placement (candidates: the About page, the developer settings page,
   or a low-emphasis corner of the shared page frame) and the text shown for
   non-release builds. Includes design review of the chosen location at
   desktop and mobile widths.

## Execution log

- Opened from a release investigation: production reports `"unknown"` for
  every release since 1.1.926; root cause above.
