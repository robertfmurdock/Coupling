# CPL-126 — Reduce build warnings after upgrades

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-17):** 2 hours.

Started around 15:35 EST on 2026-12-17 by the local clock. This rough estimate
includes recompilation and browser test waits. There is little comparison data.
The main uncertainty is how many diagnostics originate in dependencies.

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

## Plan

1. Commit the start record.
2. Identify repeated warnings and their owners. Fix mechanical causes in
   independently verifiable groups and record remaining risks.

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
