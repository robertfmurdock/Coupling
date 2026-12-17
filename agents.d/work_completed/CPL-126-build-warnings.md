# CPL-126 — Reduce build warnings after upgrades

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-17):** 2 hours.

Started around 15:35 EST on 2026-12-17 by the local clock. This rough estimate
includes recompilation and browser test waits. There is little comparison data.
The main uncertainty is how many diagnostics originate in dependencies.

Completed on master around 15:48 EST on 2026-12-17 by the local clock.
Elapsed about 13 minutes, roughly 10 minutes focused including investigation.
Gradle recompilation and browser tests accounted for most waiting.

## Goal and constraints

Make actionable problems easier to see in a normal build. Fix safe causes in
our code and configuration. Preserve runtime behavior, supported targets,
test coverage and diagnostic visibility. Document risky or upstream work.

## Feature flow

Developer runs `./gradlew check` → Gradle configures modules → compilers and
test runners report diagnostics → developer sees remaining issues in the console.
This card ends at local verification.

## Acceptance evidence

Compare output from the same emitting tasks before and after, forcing execution
where caching would hide warnings. Check that the targeted messages disappear
and run the full check for regressions. Warnings can pass delivery checks, so
inspect actual output as well as exit status.

## Outcome

Project-owned npm declarations, JSON compilation, CLI test startup and
Compose startup no longer emit the targeted diagnostics. Fresh builds can
still report KFC's Vite declaration, six SDK fragments unused by the CLI
but referenced elsewhere, Express dynamic imports in webpack and large
Vite chunks. Avoid suppressing those diagnostics or changing bundling here.

## Execution Log

- Opened after upgrade noise was reported. No baseline assumed.
- Fresh configuration produced 16 Kotlin warning blocks with 83 suggested
  replacements. Migrated all 82 project-owned declarations to source-set
  dependencies, including webMain and four custom E2E source sets. Removed
  the duplicate d3-array entry and retired JsConstraintExtension and its
  deprecated Gradle DSL adapter after the last caller moved. Source search
  found no remaining consumers. All 79 generated package manifests matched
  the baseline byte for byte after kotlinNpmInstall.
- KFC 19.21.0 supplies the remaining webMain Vite declaration. Its plugin
  source calls implementation(devNpm(...)). Leave the warning visible until
  the plugin adopts npmDev.
- Rebuilding exposed generated Kotlin warnings missed by incremental checks.
  Strict JVM and JS compilation reproduced 76 diagnostics. Kept serializer
  aliases on properties and used their underlying model IDs in constructor
  casts. Applied the existing constructor-level unchecked cast annotation to
  scalar lists as well as maps. Removed the JSON module's opt-out from strict
  compilation and tracked the local generator as a Gradle input.
- Compared old and new generator output for both schema orders. The same
  84 classes matched after accounting for the intended cast and annotation
  changes. Separate CLI runs can reorder fields of types extended in the
  prerelease schema. No schema or property changes were needed.
- Isolated JNA's restricted method warning to :cli:jvmTest and reused the
  packaged launcher's native access argument there. Both Compose paths now
  skip automatic image builds because docker-compose.yml specifies only
  prebuilt images. Both composeUp tasks still ran and localExpressSmoke
  reached express-local without the two empty-build warnings.
- Two Playwright navigation cases caught a local WebSocket closing before
  connection on the first rebuild. The same checks passed unchanged on
  rerun and during JSON validation. CPL-110 documents similar timing.

## Closeout review

A developer running `./gradlew check` can distinguish the remaining
third-party and bundle warnings from the fixed local causes. The review
followed the build through verification. Publication was unchanged.

- 3fdaeda62 moved 16 module scripts to the shared
  [npm helper](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/js/NpmConstrained.kt).
  Fresh configuration and manifest comparison verified package scope and
  version preservation, including the [E2E suites](../../e2e/build.gradle.kts).
- 1292b3e8f connected [generator inputs](../../libraries/json/build.gradle.kts)
  to strict compilation. The [visitor](../../libraries/json/gql-kotlin-generator-fork/cjs/visitor.js)
  uses one rule for unchecked map and list casts. The generator comparison
  above checked properties and constructors independently of compiler output.
- 9b2618c54 reused the [CLI](../../cli/build.gradle.kts) launcher option in
  the test JVM. A forced test run verified JNA startup. The
  [root](../../build.gradle.kts) and [Dynamo](../../libraries/repository/dynamo/build.gradle.kts)
  configurations retained service startup without requesting image builds.
  Revisit that setting if a service starts building its own image.
