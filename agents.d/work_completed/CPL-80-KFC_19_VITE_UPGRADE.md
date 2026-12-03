# CPL-80 — Client builds and serves on kfc 19

**Work card protocol: 2**

## Goal and Constraints

Move the client off kfc 18.8.0, which had been pinned without a recorded reason,
to the current kfc (19.20.0), and keep the production bundle and the Vite dev
server behaving as before. No product or runtime behavior change.

## Feature Flow

```
cdn.settings.json ──► lookupCdnUrls ──► client/build/cdn/cdn.json
(client/vite/)          (CacheableNodeExec)        │
      │                                            │ VITE_CDN_JSON_PATH
      ▼                                            ▼ (bundlerEnvironment → .env.local)
jsBrowser{Production,Development}VitePrepare ──► npm project dir
  (kfc: syncs every top-level file of client/vite/,     │
   deletes any other top-level file it finds)           ▼
                                   jsBrowserProductionVite / jsViteDev
                                   (client/vite/vite.config.mjs, root "kotlin")
```

kfc 19 owns the top level of the client npm project directory. Build-owned
inputs either live in `client/vite/` (static) or outside that directory and are
passed by path (generated).

## Acceptance Evidence

- `./gradlew check` passes.
- `:client:jsBrowserProductionVite` builds; output contains the `style`,
  `animations` and `mobile-drag-drop` CSS, the esm.sh import map and favicons.
- `:client:jsViteDev`, started with no prior `cdn.json`, runs `lookupCdnUrls`,
  serves `index.html` with the import map, and serves both client CSS files and
  `Coupling-client.mjs`.

## Outcome

Delivered in one slice. kfc 19.20.0 with the pin removed; yarn lock moved Vite
8.0 → 8.3.5 and rolldown 1.2 → 1.3.4.

Not addressed: Vite's dependency scan fails on the EJS template in
`client/src/jsMain/resources/index.html` ("Unexpected JSX expression") and
skips pre-bundling in dev. It reproduces identically on kfc 18.8.0 and does not
block serving.

## Execution Log

- The kfc 19 prepare task reads `client/vite/vite.config.mjs` (previously
  `client/vite.config.mjs`) and silently falls back to a generated default
  config when absent. Under the default, Vite had no `root: "kotlin"` and could
  not resolve the absolute `/com/zegreatrob/coupling/client/*.css` imports.
  Moved the config to the new location.
- The kfc 19 prepare task syncs each top-level file of `client/vite/` into the
  npm project directory and deletes top-level files with no counterpart there.
  That removed `cdn.settings.json` and the generated `cdn.json`. Because the
  deletion is not a declared output, Gradle still considered `lookupCdnUrls` up
  to date, so ordering (`mustRunAfter`) could not fix it. Decision: move
  `cdn.settings.json` into `client/vite/` (kfc copies it; `copyCdnSettings`
  removed) and write `cdn.json` to `client/build/cdn/`, passed to the Vite
  config as `VITE_CDN_JSON_PATH` via kfc's `bundlerEnvironment` (kfc adds the
  `VITE_` prefix; the config reads it with `loadEnv`).
- Gradle best-practices review of the slice: replaced `dependsOn` on
  `jsBrowserProductionVite` with output-to-input wiring from `lookupCdnUrls`.
  The `bundlerEnvironment` value must be resolved at configuration time because
  kfc only offers `set(String, String)`; accepted, as it is a stable build
  directory path.
- Manual dev-server check found the CDN lookup wired to `jsBrowserDevelopmentRun`,
  a webpack task kfc skips; dev previously worked only because a stale
  `cdn.json` survived in the npm directory. Moved the wiring to `jsViteDev` and
  removed the dead block.
