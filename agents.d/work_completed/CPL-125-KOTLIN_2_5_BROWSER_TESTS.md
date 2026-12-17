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

First closed approximately 2026-12-17 15:11 EST, observed on master at
e3080b5f8 after validation. Elapsed about 45 minutes. Focused about
40 minutes including experiments and validation, with a short interval
between the viability check and the decision to proceed.

Reopened at approximately 15:13 EST and completed on master at about
15:20 EST on 2026-12-17, based on the local trial and integration session.
Total elapsed about 55 minutes and focused about 45 minutes, including
the production Webpack comparison and SDK reruns.

## Goal and constraints

Resume normal catalog updates for Kotlin, JSMints and Testmints. Preserve
production and development code splitting and failure-only sanitized traces.
Keep the workaround visible at upgrade time without pinning Kotlin again.

## Feature flow

```text
Gradle catalogs → Kotlin/JS link → browser test executable → Webpack → Chrome
                              ↘ application executables → Vite → browser
Server per-file link → production Webpack → app.js → local Express and Lambda archive
Playwright test → page context → staged failure trace → sanitized archive
```

## Acceptance evidence

Reproduce the startup crash with the default linker and exercise the same
browser suite with a test-only override. Compare production assets with
the compiler held fixed and open Welcome in both Vite builds. Exercise
trace retention and cleanup. Load the archived server entry point, exercise
local HTTPS health and run the repository check. Publication and
deployed browser performance are outside this change.

## Outcome

Kotlin 2.5.0 and both companion libraries are unpinned. Only the client
browser-test linker needs temporary per-module output. Revisit it on the
next Kotlin release. The server uses production Webpack with per-file Kotlin.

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
  Remove the catalog reminder when the browser tests work without the flag.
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
  The plugin catalog flags the next Kotlin review without blocking upgrades.
  The initial integration included separate removal checks for both overrides.
- Reopened 2026-12-17 around 15:13 EST to investigate whether development
  Webpack was needed for the server. Commit c2f345cad switched modes during
  an AWS SDK rollback in 2022 without recording a continuing requirement.
- Production Webpack with per-file Kotlin reduced app.js from 14.02 MB to
  3.33 MB and the Lambda ZIP from 2,035,288 to 1,003,089 bytes. Node 24
  loaded the same six exports. Removed the server linker override and
  narrowed the upgrade reminder to the browser tests.

## Closeout review

The same upgrade now exercises the browser, server and trace paths locally.
All changes extend existing components. No new test runner or packaging task
was introduced.

- **Trigger and build.** [Plugin catalog](../../coupling-plugins/gradle/libs.versions.toml)
  and [root catalog](../../gradle/libs.versions.toml) supply the compiler and
  library versions. The [legacy router](../../libraries/kotlin-react-router-dom-legacy/build.gradle.kts)
  declares its CSS tooling through npmDev. The existing Yarn lock tracks
  the resolved tools.
- **Browser verification.** [Client tasks](../../client/build.gradle.kts)
  link Karma tests per module. In Chrome,
  [contributionSummaryStaysVisibleWhenSurroundingPageOverflows](../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/PageLayoutTest.kt)
  renders a double-width host and checks the summary stays in the viewport.
  A startup crash prevents this assertion. The separate Vite application
  retained 117 JS chunks and a distinct Kotlin runtime after the library upgrades.
  In Node,
  [whenMultipleSelectedPinsAreClickedWillDeselectAll](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/PrepareSpinTest.kt)
  waits for both clicked IDs in the deselected group.
- **Server verification and packaging.** [Server tasks](../../server/build.gradle.kts)
  link per file. [Production Webpack](../../server/webpack.config.js) bundles
  the Kotlin output for Node. The existing
  [localExpressSmoke](../../build.gradle.kts) checks the health response and
  runner header through Caddy. [cloudFormationArchive](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy.gradle.kts)
  consumes the same directory. Local export inspection covers module startup.
  The final ZIP matched the trial archive byte for byte. The trial exercised
  Playwright and explicitly reran the JVM and JS SDK suites against local
  Express. Lambda invocation and publication remain outside this card.
- **Trace consumer.** [ShareableTraceRecording](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/ShareableTrace.kt)
  delegates recording to the page context and retains ownership of sanitization.
  In [ShareableTraceTest](../../e2e/src/jsPlaywrightTest/kotlin/com/zegreatrob/coupling/e2e/test/ShareableTraceTest.kt),
  `finishingAFailedRecordingRetainsDiagnosticsWithoutCredentials` checks
  snapshots and redacted requests, `finishingAPassingRecordingLeavesNoArchive`
  checks discard, and `aRetentionFailureLeavesNoArchiveOrStagedRecording`
  checks cleanup after a failed write.

The whole-change Gradle review confirmed lazy task configuration and
compiler flags confined to their owning tasks. The Testmints and testing
review traced the two-pin exercise through the awaited assertion and
checked trace cleanup on both outcomes. The architecture and code-style
review found no need for a shared linker convention or production UI edits.
The follow-up build review confirmed that the existing server compile task
tracks the Webpack configuration and no longer overrides Kotlin output.
The implementation started before the card request, so the initial card
commit records prior work. No release or push was part of this change.
