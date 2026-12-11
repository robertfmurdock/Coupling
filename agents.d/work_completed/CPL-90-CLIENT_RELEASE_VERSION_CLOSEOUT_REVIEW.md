# CPL-90 — Review how the running client version reaches the About page

**Work card protocol: 3**

## Goal and constraints

Apply the [closeout review](../context/WORK_CLOSEOUT.md#closeout-review) to
[CPL-85 — Show the running client release version](CPL-85-CLIENT_RELEASE_VERSION_VISIBILITY.md).
Keep the component map and test walkthrough here and preserve the original
delivery record. Resolve findings within the existing version contract.

## Feature Flow

Read from the user's About-page question back to the source of the version.
Arrows point toward the source. Handoff labels name the data passed in the
opposite direction.

```mermaid
flowchart LR
    About["Client · About page"] -->|ClientConfig.clientVersion| Bootstrap["Client · bootstrap"]
    Bootstrap -->|window.clientVersion| Server["Server · index route"]
    Server -->|versioned index.html| Publish["Publication · uploadToS3"]
    Publish -->|Vite output directory| Build["Build · production Vite"]
    Build -->|client version| Policy("Build · release version policy")
```

The rounded box was introduced by CPL-85. Square boxes are existing stages.
The production build can also feed the local stack directly, which is how the
About capture exercises the built index before publication.

### Component map

- **Client · About page.** The existing public
  [router](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/routing/CouplingRouter.kt)
  supplies the app config to [AboutPage](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/AboutPage.kt).
  CPL-85 extended the page to pass the version to the existing
  [About frame](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/AboutPageContent.kt),
  added the label below the player cards, then moved the frame to
  `client/components`. The [demo](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/demo/DemoPageFrame.kt)
  calls the same frame with no version, so its frame omits the label.
  [Label change](https://github.com/robertfmurdock/Coupling/commit/ee75079a7) ·
  [Frame move](https://github.com/robertfmurdock/Coupling/commit/4f2d37b4c).
- **Client · bootstrap.** Existing [App bootstrap](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/App.kt)
  reads the window value, maps blank, undefined, or null to `unknown`, and
  passes `ClientConfig` to the application. It installs
  [client log capture](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/ClientLogCapture.kt)
  with the same version. CPL-85 added the About consumer of this existing contract.
- **Server · index route.** The existing
  [index route](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/IndexRoute.kt)
  fetches `index.html` from the configured client URL. It rewrites resource
  links, updates the title, and injects server-provided configuration. The
  version script from the client index passes through that rewrite.
- **Publication · uploadToS3.** CPL-85 changed the existing
  [task registration](../../client/build.gradle.kts#L216) to enable upload
  through `isClientRelease` and share the normalized version with the build.
  The root release task finalizes with this upload. The existing
  [ClientPublicationTask](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTask.kt)
  consumes Vite's output directory, uploads and verifies shared assets, then
  publishes the index under `coupling/<version>/index.html`.
  [Release-only publication change](https://github.com/robertfmurdock/Coupling/commit/f803e27fc).
- **Build · production Vite.** CPL-85 changed the
  [Gradle task configuration](../../client/build.gradle.kts#L133) to supply
  the version through kfc's bundler environment and declare it as a
  [production task input](../../client/build.gradle.kts#L191).
  [Vite](../../client/vite/vite.config.mjs#L101) reads
  `VITE_COUPLING_CLIENT_VERSION` for the existing
  [HTML template](https://github.com/robertfmurdock/Coupling/blob/3c0e45642683409e792c0d815da2e37f95b6fce7/client/src/jsMain/resources/index.html#L54).
  The task checks the built index for the expected script when it runs.
  CPL-85 subsequently removed the extra cache opt-in because kfc already marks
  the task cacheable. [Version wiring](https://github.com/robertfmurdock/Coupling/commit/3c0e45642) ·
  [Built-index guard](https://github.com/robertfmurdock/Coupling/commit/8006b0a03) ·
  [Cache cleanup](https://github.com/robertfmurdock/Coupling/commit/7b28d3a0a).
- **Build · release version policy.** CPL-85 introduced
  [ClientReleaseVersion](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientReleaseVersion.kt).
  It trims the Gradle project version and maps snapshots, blanks, `0.0.0`, and
  `unspecified` to `development`. The upload predicate uses that same mapping.
- **Tooling · visual capture.** CPL-85 added the `about-page` fixture to the
  [existing capture runner](../../e2e/src/jsVisualEvidence/kotlin/com/zegreatrob/coupling/e2e/visual/CaptureFixture.kt#L90).
  It opens the public About route, waits for readiness, scrolls to the bottom,
  and requires a client version label before capturing the frame.
  [Fixture guard change](https://github.com/robertfmurdock/Coupling/commit/11073899a).

## Test walkthrough

A support conversation can start with the version the user reads at the bottom
of About. Follow that question from the public route back to the release build.

1. **Client · About page.** The outermost automated example opens the public
   route and checks its heading.
   [`aboutPageWillRenderSuccessfully`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/AccountPagesE2ETest.kt#L14).
   The version handoff is checked one boundary inward. The page is rendered
   with a supplied config, and an exact label query fails if the page drops
   the version. The frame tests check DOM order and verify that a rendered
   demo-style frame with no version omits the label. The real-browser frame
   tests add geometry and computed normal-text contrast.
   [`showsTheRunningClientVersionFromConfig`](../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/AboutPageTest.kt#L16) ·
   [`givenVersionIsShownAfterThePlayerCards`](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/AboutPageContentTest.kt#L22) ·
   [`frameWithoutAVersionShowsNoVersionLabel`](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/AboutPageContentTest.kt#L39) ·
   [`showsTheClientVersionBelowThePlayerCards`](../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/AboutPageTest.kt#L26) ·
   [`clientVersionMeetsNormalTextContrastOnTheFrame`](../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/AboutPageTest.kt#L41).
2. **Client · bootstrap and Server · index route.** The recorded local-stack
   captures show the About page with `Client 1.1.974` at desktop and narrow
   viewports and `Client development` in a narrow non-release build. These
   built-client examples cover the serving and bootstrap handoff. The capture
   guard checks label presence. The fixture unit test checks the capture report,
   fixture identity, and conditions. Bootstrap's missing-version fallback is
   supported by source inspection. The frame's omission test covers its
   absent prop, a different branch.
   [Recorded captures](https://github.com/robertfmurdock/Coupling/issues/3501) ·
   [`aboutPageIsARepeatableVisualEvidenceFixture`](../../e2e/src/jsTest/kotlin/com/zegreatrob/coupling/e2e/visual/CaptureEvidenceTest.kt#L59).
3. **Publication · uploadToS3.** CPL-85 records that 1.1.974 published an
   index containing its own version and that the live site served it. The
   Testmints task scenarios use a stub AWS CLI and separate starting states.
   A new release copies its index to the requested version key and preserves
   older objects. Matching retries verify the checksum without downloading
   the asset, or compare bytes for a composite checksum. A conflicting asset
   leaves the existing objects intact and prevents the index write. An index
   conflict preserves the published bytes.
   [CPL-85 outcome](CPL-85-CLIENT_RELEASE_VERSION_VISIBILITY.md#outcome) ·
   [`new release publishes its index and preserves older shared assets`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTest.kt#L63) ·
   [`matching objects allow a retry without downloading the asset`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTest.kt#L24) ·
   [`matching asset with a composite checksum is verified by its bytes`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTest.kt#L37) ·
   [`asset conflict stops publication before writing the index`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTest.kt#L49) ·
   [`index conflict preserves the published index`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTest.kt#L12).
4. **Build · production Vite and release version policy.** CPL-85's recorded
   cache exercise switched from the local version to a release version and back.
   The observed index value changed with the version, and the return to the
   local value restored its own cached output. The recorded old-environment-key
   regression failed the built-index guard. The policy tests exercise
   release and development mapping and the predicate used to enable upload.
   The predicate example exercises classification directly.
   [CPL-85 execution log](CPL-85-CLIENT_RELEASE_VERSION_VISIBILITY.md#execution-log) ·
   [`release versions are baked in unchanged`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientReleaseVersionTest.kt#L9) ·
   [`non-release versions are baked in as development`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientReleaseVersionTest.kt#L16) ·
   [`only release versions are published`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientReleaseVersionTest.kt#L23).

## Outcome

The publication input now carries the dependency on the build that creates it.
The release-version dry run produced the same ordered task list before and
after removing the explicit dependency, with Vite scheduled before upload.
[Gradle task dependency guidance](https://docs.gradle.org/current/userguide/best_practices_tasks.html#avoid_depends_on).

The recorded captures show the exact labels from release and development
builds. The automated checks cover the built value and the page handoff at
their respective boundaries. Together these provide sufficient evidence for
this retrospective. The inherited missing-version fallback remains covered
by inspection.

## Execution Log

- Selected CPL-85 because the About label depends on browser configuration,
  build inputs, and publication agreeing on the version.
- The shipped task registration supplied Vite's output directory as the upload
  input and duplicated that dependency explicitly. The output provider now
  owns that edge, and the release dry run confirmed the existing task order.
- The current server index route rewrites the document while preserving the
  client version script. The route smoke test and capture guard establish
  reachability and label presence. The exact release and development labels
  are recorded in the capture issue.
- Reopened after review identified that `ClientPublicationTest` combined five
  attempts in one fixture without Testmints phases. Each attempt now has its
  own initial state and publication exercise. The asset-conflict scenario
  also verifies that the task never attempts the index write.
