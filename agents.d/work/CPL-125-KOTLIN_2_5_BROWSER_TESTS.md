# CPL-125 — Upgrade to Kotlin 2.5 without losing client code splitting

**Work card protocol: 3**

## Time

Started approximately 2026-12-17 14:25 EST, from the first local experiment.
The card was requested during implementation, after the compatibility trials.

**Remaining-work estimate (2026-12-17):** 1 hour.

Includes adaptation of Playwright tracing, integration checks and review.
Assumes the local stack is available. The main uncertainty is compiler
compatibility outside the client. CPL-80 covered a related Vite change but
offers little calibration for a compiler upgrade.

## Goal and constraints

Resume normal catalog updates for Kotlin, JSMints and Testmints. Preserve
production and development code splitting and failure-only sanitized traces.
Keep the workaround visible at upgrade time without pinning Kotlin again.

## Feature flow

```text
Gradle catalogs → Kotlin/JS link → browser test executable → Webpack → Chrome
                              ↘ application executables → Vite → browser
Server production link → Webpack → app.js → local Express and Lambda archive
Playwright test → page context → staged failure trace → sanitized archive
```

## Acceptance evidence

Reproduce the startup crash with the default linker and exercise the same
browser suite with a test-only override. Compare production assets with
the compiler held fixed and open Welcome in both Vite builds. Exercise
trace retention and cleanup. Load the archived server entry point, exercise
local HTTPS health and run the repository check. Publication and
deployed browser performance are outside this change.

## Plan

1. Record the experiments and upgrade decision.
2. Deliver both catalogs, lockfile, compiler compatibility and tracing in
   one slice. Review the complete change and archive after integration.

## Execution Log

- On Kotlin 2.4.21, project-wide client per-module output collapsed 117 JS
  chunks to two. Initial static JS grew from 358 to 626 KB summed gzip.
  Keep per-file for Vite. KFC overrides the project granularity property.
- On 2.5.0 with the previous library pins, per-file Webpack failed reading
  VOID before Karma could run tests. Passing -Xir-per-module only to the
  test linker left Vite production output byte-identical to the 2.5 control.
  Both had 117 chunks and 371 KB initial gzip. These are offline estimates.
  Chrome rendered Welcome on the dev server and from production assets with
  local settings. The dev HTML scan and unexpected ampersand diagnostics
  also reproduced on 2.4.21.
- On the next Kotlin upgrade, check [KT-92360](https://youtrack.jetbrains.com/issue/KT-92360),
  remove the test flag and rerun `./gradlew :client:jsBrowserTest --rerun`.
  Also retry the server without its flag using `./gradlew :localExpressSmoke`.
  Remove each override when its check succeeds and the catalog reminder
  once both can go.
- The upgraded JSMints runner restored dashboard task configuration. Its
  BrowserContext can start and stop tracing after login. Keep automatic
  retention disabled so only sanitized failures reach the upload directory.
- Kotlin 2.5 rejected Apollo-generated scalar annotations under warnings as
  errors in client main. Limit the diagnostic exception to that compilation.
  The E2E compiler accepted its queries without the anticipated exception.
- JSMints now accepts wait options after the native callback. Use the
  suspending TestingLibraryReact helper so PrepareSpinTest waits for
  deselection. The new dependency graph replaces wdio-html-nice-reporter
  with @wdio/html-reporter. Checked the tracked sources for remaining users.
- Awaiting the multiple-pin assertion exposed a false positive. It queried
  only the first ID and expected two matches. Click each distinct pin and
  compare the deselected IDs. No change to the spin UI.
- The client-only experiment missed the production server. The local stack
  refused connections and loading the assembled app.js directly failed
  reading Comparable during boxed Long initialization. The production
  Kotlin executable goes through development-mode Webpack. Restrict the
  second override to that linker and keep the existing Webpack settings.
  The 2.5 app.js went from 19.7 MB failing to 14.0 MB loadable. The local
  Lambda archive contained the same executable and exposed all six expected
  functions. No cloud resources were changed.
- Integrated Kotlin 2.5.0, JSMints 6.19.11 and Testmints 12.7.32 together.
  The catalogs flag the next Kotlin review without blocking upgrades.
  Both Webpack workarounds have independent removal checks.
