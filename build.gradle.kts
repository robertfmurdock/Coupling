
import com.avast.gradle.dockercompose.tasks.ComposeUp
import com.fasterxml.jackson.databind.ObjectMapper
import com.zegreatrob.coupling.plugins.docs.CheckMarkdownLinks
import com.zegreatrob.coupling.plugins.testlogging.readAttributionCoverage
import com.zegreatrob.coupling.plugins.testlogging.registerTestLogCliTask
import com.zegreatrob.coupling.plugins.util.fetchAwsSsmParameter
import com.zegreatrob.coupling.plugins.util.localStackRuntimeAttribute
import com.zegreatrob.tools.dashboard.CollectJUnitCounts
import com.zegreatrob.tools.dashboard.WriteDashboardTestSummary
import org.gradle.api.tasks.testing.AbstractTestTask
import org.jetbrains.kotlin.gradle.targets.js.npm.tasks.RootPackageJsonTask
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnResolution
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootEnvSpec
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension
import java.time.Duration

plugins {
    id("com.zegreatrob.coupling.plugins.versioning")
    id("com.zegreatrob.coupling.plugins.linter")
    alias(libs.plugins.tools.dashboard.test.summary)
    alias(libs.plugins.gradle.docker.compose)
    alias(libs.plugins.distribution.sha)
    alias(libs.plugins.tools.digger)
    alias(libs.plugins.version.catalog.update)
    alias(libs.plugins.apollo) apply false
    java
}

plugins.withType<YarnPlugin> {
    // Ktor's JS client (ktor-client-core 3.6.2) pins ws 8.20.1, which has advisories fixed in 8.23.0.
    // Remove once Ktor's own pin reaches a fixed release. The forced version follows the js-dependencies
    // declaration so automated dependency updates keep it current.
    val jsDependencies = providers.fileContents(layout.projectDirectory.file("libraries/js-dependencies/package.json"))
    val wsVersion = jsDependencies.asText.map {
        ObjectMapper().readTree(it).path("dependencies").path("ws").asText().ifEmpty {
            error("libraries/js-dependencies/package.json must declare ws for the root ws resolution")
        }
    }
    the<YarnRootExtension>().resolutionsProperty.add(wsVersion.map { YarnResolution("ws").apply { include(it) } })

    // KGP writes resolutions into the root package.json without declaring them as an input.
    val resolutions = the<YarnRootEnvSpec>().resolutions.map { list ->
        list.map { "${it.path} include=${it.includedVersions} exclude=${it.excludedVersions}" }
    }
    tasks.withType<RootPackageJsonTask>().configureEach {
        inputs.property("yarnResolutions", resolutions)
    }

    val discardYarnLock = tasks.register<Delete>("discardYarnLock") {
        description = "Deletes the stored and working yarn locks so every npm dependency resolves afresh."
        delete(layout.projectDirectory.file("kotlin-js-store/yarn.lock"), layout.buildDirectory.file("js/yarn.lock"))
    }
    tasks.named("kotlinRestoreYarnLock") { mustRunAfter(discardYarnLock) }
    tasks.register("refreshYarnLock") {
        group = "dependency updates"
        description = "Re-resolves every npm dependency to the newest version its declared range allows."
        dependsOn(discardYarnLock, "kotlinUpgradeYarnLock")
    }
}

val lycheeVersion = libs.versions.lychee.get()
val lycheeDependency = configurations.dependencyScope("lycheeDependency")
val lycheeArchive = configurations.resolvable("lycheeArchive") {
    extendsFrom(lycheeDependency.get())
}
val lycheePlatform = providers.systemProperty("os.name").zip(providers.systemProperty("os.arch")) { os, architecture ->
    when (os to architecture) {
        "Mac OS X" to "aarch64" -> "aarch64-apple-darwin"
        "Mac OS X" to "x86_64" -> "x86_64-apple-darwin"
        "Linux" to "aarch64" -> "aarch64-unknown-linux-musl"
        "Linux" to "amd64" -> "x86_64-unknown-linux-musl"
        else -> throw GradleException("Lychee is not configured for $os ($architecture)")
    }
}
repositories {
    exclusiveContent {
        forRepository {
            ivy {
                name = "Lychee GitHub releases"
                url = uri("https://github.com/lycheeverse/lychee/releases/download")
                patternLayout { artifact("lychee-v[revision]/[artifact]-[classifier].[ext]") }
                metadataSources { artifact() }
            }
        }
        filter { includeModule("lycheeverse", "lychee") }
    }
}

dependencies {
    addProvider(lycheeDependency.name, lycheePlatform.map { "lycheeverse:lychee:$lycheeVersion:$it@tar.gz" })
}

val checkMarkdownLinks = tasks.register<CheckMarkdownLinks>("checkMarkdownLinks") {
    repositoryRoot.set(layout.projectDirectory)
    archive.from(lycheeArchive)
    archiveChecksum.set(lycheePlatform.map {
        when (it) {
            "aarch64-apple-darwin" -> "c9d3740ea2d891854d37116c9fba840f37b6e7c89d330e7db84ac333631c4977"
            "x86_64-apple-darwin" -> "887503a9cff667d322b8d0892b40bf49976eb9507af8483220a3706cdad55978"
            "aarch64-unknown-linux-musl" -> "5d0b0e3aeab240f41920c633a6eaf97599be6eedda034b36e858ede7dba5e535"
            "x86_64-unknown-linux-musl" -> "73657a111819a30c47c08352896796f23d64e4eb2b3ed39b6d32149241566fc5"
            else -> error("Missing Lychee checksum for $it")
        }
    })
}

val collectDashboardResults = tasks.register<CollectJUnitCounts>("collectDashboardResults") {
    testOutputDirectories.from(
        (subprojects + project).map { it.layout.buildDirectory.dir("test-results") },
        layout.projectDirectory.dir("coupling-plugins/build/test-results"),
    )
    countsFile.set(layout.buildDirectory.file("dashboard/finalized-test-counts.json"))
}

val dashboardSummary = tasks.named<WriteDashboardTestSummary>("dashboardTestSummary") {
    countsFiles.setFrom(collectDashboardResults.flatMap { it.countsFile })
    headSha.set(providers.environmentVariable("DASHBOARD_HEAD_SHA").orElse(providers.environmentVariable("GITHUB_SHA")))
}

allprojects {
    val verificationTasks = tasks.matching { it.name == "check" || it is AbstractTestTask || it.name == "e2eRun" }
    verificationTasks.configureEach {
        finalizedBy(dashboardSummary)
    }
    collectDashboardResults.configure { mustRunAfter(verificationTasks) }
}

dockerCompose {
    setProjectName("Coupling-root")
    startedServices.set(listOf("express", "caddy", "dynamo"))
    removeOrphans.set(true) // Retires the old Offline container on the first Express startup.
    containerLogToDir.set(project.file("build/test-output/containers-logs"))
    waitForTcpPorts.set(false)
    waitForHealthyStateTimeout.set(Duration.ofSeconds(90))
    // Compose shares its environment across up, down and log collection.
    val requests = gradle.startParameter.taskNames
    val maintenanceOnly = requests.isNotEmpty() && requests.all {
        it.removePrefix(":") in setOf("composeDown", "composeDownForced", "composeLogs", "collectResults")
    }
    if (!maintenanceOnly) {
        environment.put("STRIPE_PUBLISHABLE_KEY", providers.fetchAwsSsmParameter("/prerelease/stripe_pk"))
        environment.put("STRIPE_SECRET_KEY", providers.fetchAwsSsmParameter("/prerelease/stripe_sk"))
    }
}

val localStackRuntime = configurations.create("localStackRuntime") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
    attributes.attribute(localStackRuntimeAttribute, "directory")
}
dependencies {
    localStackRuntime(project(":server"))
    localStackRuntime(project(":server:local-express"))
    localStackRuntime(project(":client"))
}

tasks.register("localExpressSmoke") {
    group = "verification"
    description = "Verifies the local Express runner through HTTPS using the Caddy CA."
    dependsOn(tasks.named("composeUp"))
    val caddyCa = providers.environmentVariable("HOME").map { "$it/caddy_data/caddy/pki/authorities/local/root.crt" }
    val headers = providers.exec {
        commandLine(
            "curl", "--cacert", caddyCa.get(), "--fail", "--silent", "--show-error",
            "--retry", "3", "--retry-all-errors", "--retry-delay", "1", "--retry-max-time", "10",
            "--max-time", "10", "--output", "/dev/null", "--dump-header", "-",
            "https://localhost/api/health",
        )
    }.standardOutput.asText
    doLast {
        val expected = "x-coupling-runner: express-local"
        check(headers.get().lineSequence().any { it.trim().equals(expected, ignoreCase = true) }) {
            "Expected the local Express runner at https://localhost."
        }
        logger.lifecycle("Coupling test backend: express-local")
    }
}

tagger {
    releaseBranch = "master"
    githubReleaseEnabled.set(true)
}

digger {
    // Anchored to the subject because commit bodies carry bracketed text, such as `dependabot[bot]` trailers.
    storyIdRegex.set(Regex("^\\[(?<storyId>CPL-\\d+|update-deps|create-pull-request)\\]"))
}

val testLogToolsRunner = configurations.create("testLogToolsRunner") {
    isCanBeResolved = true
    isCanBeConsumed = false
    attributes {
        attribute(Attribute.of("org.jetbrains.kotlin.platform.type", String::class.java), "jvm")
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE, objects.named(TargetJvmEnvironment.STANDARD_JVM))
        attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 22)
    }
}

dependencies {
    add(testLogToolsRunner.name, enforcedPlatform(dependencies.project(path = ":libraries:dependency-bom")))
    add(testLogToolsRunner.name, "org.jetbrains.kotlinx:kotlinx-serialization-core")
    add(testLogToolsRunner.name, "org.jetbrains.kotlinx:kotlinx-coroutines-core")
    add(testLogToolsRunner.name, dependencies.project(path = ":cli:test-log-tools"))
}

tasks {
    val testJsonlFilePath = rootProject.layout.buildDirectory.file("test-output/test.jsonl").map { it.asFile.absolutePath }
    val testRunIdentifier = providers.provider { System.getProperty("testRunIdentifier") ?: "unknown-run" }
    val validateReportFilePath = rootProject.layout.buildDirectory.file("reports/test-logs/validate-test-jsonl.json").map { it.asFile.absolutePath }
    val analyzeReportFilePath = rootProject.layout.buildDirectory.file("reports/test-logs/analyze-test-jsonl.json").map { it.asFile.absolutePath }
    val validateTestJsonl = project.registerTestLogCliTask(
        name = "validateTestJsonl",
        command = "validate",
        reportFilePath = validateReportFilePath,
        descriptionText = "Validates build/test-output/test.jsonl for minimum required schema.",
        testJsonlFilePath = testJsonlFilePath,
        testLogToolsRunner = testLogToolsRunner,
        testRunIdentifier = testRunIdentifier,
    )

    val analyzeTestJsonl = project.registerTestLogCliTask(
        name = "analyzeTestJsonl",
        command = "analyze",
        reportFilePath = analyzeReportFilePath,
        descriptionText = "Analyzes test coverage and TestMints phase logging in build/test-output/test.jsonl.",
        testJsonlFilePath = testJsonlFilePath,
        testLogToolsRunner = testLogToolsRunner,
        testRunIdentifier = testRunIdentifier,
    )

    val reconcileTestJsonl = project.registerTestLogCliTask(
        name = "reconcileTestJsonl",
        command = "reconcile",
        reportFilePath = rootProject.layout.buildDirectory.file("reports/test-logs/reconcile-test-jsonl.json").map { it.asFile.absolutePath },
        descriptionText = "Appends INCOMPLETE run closures for attributable historical test-log violations.",
        testJsonlFilePath = testJsonlFilePath,
        testLogToolsRunner = testLogToolsRunner,
        strictFlags = emptyList(),
    )

    val validateTestJsonlHistory = project.registerTestLogCliTask(
        name = "validateTestJsonlHistory",
        command = "validate-history",
        reportFilePath = rootProject.layout.buildDirectory.file("reports/test-logs/validate-test-jsonl-history.json").map { it.asFile.absolutePath },
        descriptionText = "Strictly validates all unreconciled test-log history.",
        testJsonlFilePath = testJsonlFilePath,
        testLogToolsRunner = testLogToolsRunner,
    )

    val assertCommandAttributionCoverage = register("assertCommandAttributionCoverage") {
        group = "verification"
        description = "Asserts command logs are 100% test-attributed for attribution-required tasks."
        dependsOn(analyzeTestJsonl)
        doLast {
            val coverage = readAttributionCoverage(analyzeReportFilePath.get())
            if (coverage.missingAny > 0 || (coverage.inScope > 0 && coverage.ratio < 1.0)) {
                throw GradleException(
                    "command attribution coverage check failed: in_scope=${coverage.inScope} fully_attributed=${coverage.fullyAttributed} missing_any=${coverage.missingAny} ratio=${coverage.ratio}",
                )
            }
            logger.lifecycle(
                "command attribution coverage check passed: in_scope=${coverage.inScope} fully_attributed=${coverage.fullyAttributed} missing_any=${coverage.missingAny} ratio=${coverage.ratio}",
            )
        }
    }

    check {
        dependsOn(checkMarkdownLinks)
        dependsOn(gradle.includedBuild("coupling-plugins").task(":test"))
        dependsOn(project.getTasksByName("check", true).filterNot { it.project == this.project })
        finalizedBy(validateTestJsonl)
    }
    named<ComposeUp>("composeUp") {
        mustRunAfter(":libraries:repository:dynamo:composeUp")
        inputs.files(localStackRuntime)
    }
    "versionCatalogUpdate" {
        dependsOn("libraries:js-dependencies:ncuUpgrade")
        dependsOn(provider { gradle.includedBuilds.map { it.task(":versionCatalogUpdate") } })
    }
    release {
        finalizedBy(currentContributionData)
    }
}
