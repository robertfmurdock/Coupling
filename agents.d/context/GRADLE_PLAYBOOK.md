# Gradle Playbook

Use this playbook when a task modifies Gradle build logic, dependency wiring, or
repository automation behavior.

Use `$gradle-best-practices` when reviewing or changing Gradle build logic.
If the skill is unavailable, consult the official Gradle best-practices guide
for the affected area and record that fallback in the review.

Before retaining scripts, harnesses or automation, apply
[Tooling Purpose and Lifetime](TOOLING_LIFETIME.md). For Gradle, AWS or browser
failures caused by the agent's execution environment, see the
[agent execution environment](AGENT_ENVIRONMENT.md).

## Scope Classification
- Classify the change before editing:
  - Root build logic (`build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`)
  - Module build logic (`:module/build.gradle.kts`)
  - Shared convention/plugin logic (`coupling-plugins/`)
  - Dependency/version catalog (`gradle/libs.versions.toml`,
    `coupling-plugins/gradle/libs.versions.toml`)
- Document impacted modules up front.

## Build Scheduling

Let Gradle schedule related work in one task graph. Extend an existing
lifecycle task where possible. When one task consumes another's files, wire
the producer's output provider to the consumer's input. Keep independent
branches free to run and verify a failed prerequisite blocks its consumers.

Before adding another Gradle invocation, trace the whole workflow, including
scripts that launch builds. Name the constraint requiring a separate invocation
and what crosses the boundary. A version needed at configuration time, a
different runner or credential isolation can justify a split. Separate log
headings and convenient retry commands alone don't require separate builds.
Preserve failure reporting and credential boundaries when combining work.

## Source of Truth Conventions
- Keep dependency versions in version catalog files unless an existing exception
  pattern already exists.
- Declare Kotlin/JS npm packages with `npmConstrained("package-name")` inside
  the owning Kotlin source set's `dependencies` block. It reads versions from
  `libraries/js-dependencies/package.json` and registers the package directly.
- Keep the Java major version only in the root `.java-version`. Gradle reads it
  through `javaMajorVersion()` (toolchains, launchers, the SDK certifier), and
  GitHub Actions reads it through `setup-java`'s `java-version-file`. Change
  that file to upgrade Java.
- Keep shared build behavior in convention/plugin code; avoid duplicating the
  same task/dependency/configuration across module build files.
- Keep module-specific behavior local to the owning module.
- Keep root build logic lean: do not accumulate unrelated automation tasks in
  root `build.gradle.kts` when they fit an existing subproject or a dedicated
  automation subproject (for example under `scripts/`).
- Add root-level tasks only when they are true cross-repo orchestration entry
  points that must coordinate multiple modules.

## Task and Automation Conventions
- Express repository automation as Gradle tasks executed via `./gradlew`.
- Prefer the repository's established plugin, task type, or helper for the same
  operation. Look for comparable build scripts before adding a tool or invoking
  its CLI directly. When the existing integration lacks a required capability,
  keep the direct invocation scoped to that operation and document the reason.
- Use the same task graph and artifact generation locally and in CI. CI metadata
  may enrich outputs; its absence must not skip core build or reporting behavior.
  Keep GitHub-specific integration in the workflow; see [GitHub Actions](GITHUB_ACTIONS_PLAYBOOK.md).
- Prefer typed Gradle tasks and Kotlin DSL configuration over ad hoc shell calls.
- Prefer lazy configuration APIs (`register`, providers) over eager task creation.
- For custom tasks, declare inputs/outputs when applicable to preserve
  incremental and cache-friendly behavior.
- Prefer configuration-cache-compatible task implementations and avoid patterns
  that capture script object state in task actions.
- Treat warnings as errors when practical (for build logic, Gradle/Kotlin DSL,
  and compiler/tooling surfaces) so issues are surfaced early in local and CI
  feedback loops.

### Markdown Link Verification

Run `./gradlew checkMarkdownLinks` for focused feedback. Root `check` also runs
it. The task checks local link targets and heading anchors in tracked Markdown
and skips external URLs. Stage new Markdown files before validating them.
The `scripts:markdown-links` project owns the task and runs
`remark-validate-links` from the shared node modules. Its versions live in the
js-dependencies `package.json`, so `ncuUpgrade` updates them.

### Build Cache Policy

- Keep build-cache reuse enabled for deterministic, input-complete tasks,
  including expensive test tasks. Re-running an unchanged deterministic test is
  wasted work; make every behavior-affecting value an input instead.
- Do not remove an explicit `outputs.cacheIf { true }` merely to satisfy a
  generic audit. First inspect the task's history, task type, declared
  inputs/outputs, and cache behavior. External task types may require an
  explicit opt-in even when their work is safe to reuse.
- Cacheability does not define execution order. Preserve ordering and output
  availability with task dependencies and input/output wiring; a cache hit must
  restore declared outputs before their consumers execute.
- For owned task types, prefer `@CacheableTask` when every instance of that
  type is deterministic. Use a separate cacheable subtype when only selected
  task instances meet that contract.

### Task Reference Patterns for Configuration Cache Compatibility

When referencing tasks from build configuration, use Provider APIs to avoid
realizing tasks at configuration time:

**Correct patterns (lazy, configuration-cache safe):**
```kotlin
// Access task outputs lazily via Provider
val task = tasks.named<ProcessResources>("jsProcessResources")
from(task.map { it.destinationDir })  // Provider stays lazy

// Or with property delegation (still lazy)
val task by tasks.named<ProcessResources>("jsProcessResources")
from(task.map { it.destinationDir })  // Provider stays lazy
```

**Incorrect patterns (eager, breaks configuration cache):**
```kotlin
val task by tasks.named<ProcessResources>("jsProcessResources")
from(task.destinationDir)  // BAD: realizes task at configuration time

val task = tasks.named<ProcessResources>("jsProcessResources").get()
from(task.destinationDir)  // BAD: .get() forces eager realization
```

**Key principle**: Never access task properties directly at configuration time.
Always wrap access in `.map {}`, `.flatMap {}`, or similar Provider transformations.

See: [Gradle Configuration Cache: Task access](https://docs.gradle.org/current/userguide/configuration_cache_requirements.html#config_cache:requirements:task_access)

### Choosing a Task Dependency from a Setting

`dependsOn(provider)` depends on the tasks that produce the provider's value.
Gradle reads the value as a task reference only while the producer is unknown.
A provider derived from a Gradle property reports a known producer with no tasks
once anything reads it. After that, `dependsOn(setting.map { ":taskPath" })`
silently adds nothing. Whether it works then depends on task realization order,
so it can pass in a focused run and fail under the root `check`.

To choose a task from a setting, `flatMap` the setting onto the chosen
`TaskProvider`. That task then becomes the producer. When the chosen task lives
in another project, register a lifecycle task there that performs the
`flatMap`, and depend on that task by its path. Plain path strings and
`TaskProvider`s are reliable dependencies. A mapped path string is not.
Selected values that are not dependencies, such as a file path, can use `map`
into a `Property`.

To verify a dependency, resolve it in the graph in question. Gradle's default
order can hide this failure, so ordering in a focused `--dry-run` is not proof.

### Cross-Project Dependency Patterns

First establish which files the consumer needs and whether its existing plugin
or dependency handling already delivers them. Remove obsolete copies when the
producer has no required resources; do not introduce an artifact configuration
for an empty contract. Resource-processing tasks should own their destinations;
avoid separate copy tasks writing into those same directories.

For necessary sharing, expose a producer-owned output as a consumable variant.
Give producer and consumer matching attributes that identify its contents and
format. Define whether dependencies belong in that contract; a directory of only
the producer's resources should resolve non-transitively and should not extend
runtime configurations. Keep shared attribute definitions in convention code
when real consumers reuse them.

**Example for a demonstrated resource-directory contract (not currently needed
by the SDK):**
```kotlin
// Producer (sdk/build.gradle.kts)
val resourceKind = Attribute.of("com.zegreatrob.resource-kind", String::class.java)
val jsResourcesElements = configurations.consumable("jsResourcesElements") {
    attributes {
        attribute(resourceKind, "sdk-js-main-directory")
    }
}
val processedJsResources = tasks.named<ProcessResources>("jsProcessResources")
artifacts {
    add(jsResourcesElements.name, processedJsResources.map { it.destinationDir }) {
        builtBy(processedJsResources)
        type = ArtifactTypeDefinition.DIRECTORY_TYPE
    }
}

// Consumer (client/build.gradle.kts)
val resourceKind = Attribute.of("com.zegreatrob.resource-kind", String::class.java)
val sdkJsResourceDependencies = configurations.dependencyScope("sdkJsResourceDependencies")
val sdkJsResources = configurations.resolvable("sdkJsResources") {
    extendsFrom(sdkJsResourceDependencies.get())
    isTransitive = false // This contract includes only the SDK's own directory.
    attributes {
        attribute(resourceKind, "sdk-js-main-directory")
    }
}
dependencies {
    add(sdkJsResourceDependencies.name, project(":sdk"))
}
tasks.named<ProcessResources>("jsProcessResources") {
    from(sdkJsResources) // Artifact provenance schedules the producer.
}
```

`ProcessResources` above is `org.gradle.language.jvm.tasks.ProcessResources`;
`ArtifactTypeDefinition` is `org.gradle.api.artifacts.type.ArtifactTypeDefinition`.
The role-specific configuration APIs separate declarations, consumption and
resolution. Resolve through task inputs, not during configuration. Attach the
artifact to the actual producing task and preserve its build dependency; do not
add a consumer-side `dependsOn(":sdk:jsProcessResources")`. The consumer's normal
resource task owns final assembly and its existing collision policy must remain
explicit and deterministic. If resources become transitive, define and validate
that expanded contract before enabling traversal.

**Avoid:**
```kotlin
// Anti-pattern: cross-project task reference
from(project(":sdk").tasks.named("jsProcessResources").map { ... })

// Anti-pattern: hardcoded paths
from("$rootDir/sdk/build/processedResources/js/main")
```

Cross-project task references can fail with configuration cache, and hardcoded
paths bypass Gradle's dependency tracking.

See: [Gradle: Sharing outputs between projects](https://docs.gradle.org/current/userguide/how_to_share_outputs_between_projects.html)

## Validation Ladder
- Run the smallest sufficient check first (for example `./gradlew :module:task`).
- Then run affected module checks.
- Run `./gradlew check` before each safe slice commit, as required by
  [AGENTS.md](../../AGENTS.md). Use `build`/`test` additionally when the task needs them.

### Browser Bundle and CDN Delivery Changes

Removing a CDN import or external declaration can move code into local bundles.
Compare the full emitted production JS graph, including lazy chunks, and actual
browser network evidence with app source/assets held fixed. Record any tradeoff;
fewer CDN requests alone does not establish a smaller delivered payload. Inspect
emitted consumers and surviving peer/external URLs as well as source references.
Use the [performance harness](../../e2e/performance/README.md) where applicable;
keep measured byte/request changes separate from timing claims.

## Change Coupling Rules
- Keep build logic updates and required consumer updates in one change set.
- If conventions change, update canonical context docs in `agents.d/context/`
  within the same change.
- Keep detailed Gradle conventions here; link from `AGENTS.md` rather than duplicating them.

## Experimental Kotlin Gradle APIs

`ExperimentalKotlinGradlePluginApi` is intentionally used only for Kotlin
compiler-option configuration and the CLI npm-project directory wiring. Keep
the opt-in as narrow as the Kotlin DSL allows, document the consuming code's
reason, and re-evaluate each usage when upgrading Kotlin or Gradle.

## Agent Completion Reporting for Gradle Changes
- List Gradle-related files changed and why.
- List Gradle commands executed and summarized outcomes.
- State residual risks (for example CI-only behavior, platform-specific behavior,
  config-cache implications, or checks intentionally deferred).
