
import com.avast.gradle.dockercompose.tasks.ComposeUp
import com.fasterxml.jackson.databind.ObjectMapper
import com.zegreatrob.coupling.plugins.testlogging.readAttributionCoverage
import com.zegreatrob.coupling.plugins.testlogging.registerTestLogCliTask
import com.zegreatrob.coupling.plugins.testlogging.testRunIdentifier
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
import java.io.ByteArrayOutputStream
import java.time.Duration
import javax.inject.Inject

plugins {
    id("com.zegreatrob.coupling.plugins.versioning")
    id("com.zegreatrob.coupling.plugins.linter")
    alias(libs.plugins.tools.dashboard.test.summary)
    alias(libs.plugins.gradle.docker.compose)
    alias(libs.plugins.distribution.sha)
    alias(libs.plugins.tools.digger)
    alias(libs.plugins.tools.github.checks)
    alias(libs.plugins.tools.work.cards)
    alias(libs.plugins.version.catalog.update)
    alias(libs.plugins.apollo) apply false
    java
}

workCards {
    exampleFile.set("agents.d/work_completed/CPL-82-CHROME_HTTPS_TRUST_READINESS.md")
    field("estimate") {
        section.set("Time")
        pattern.set(
            """(?i)^\s*(?:-\s+)?\*\*(?:(?:Initial|Revised) )?(?:remaining-work )?estimate\b[^:]*:\s*(?:\*\*\s*)?(\d+\s+(?:hours?|days?|weeks?))\b""",
        )
        missing.set("No estimate recorded")
    }
}

plugins.withType<YarnPlugin> {
    // Forced versions follow the js-dependencies declarations so automated dependency updates keep them current.
    val jsDependencies = providers.fileContents(layout.projectDirectory.file("libraries/js-dependencies/package.json"))
    fun forceDeclaredVersion(name: String) = the<YarnRootExtension>().resolutionsProperty.add(
        jsDependencies.asText.map {
            val version = ObjectMapper().readTree(it).path("dependencies").path(name).asText().ifEmpty {
                error("libraries/js-dependencies/package.json must declare $name for the root $name resolution")
            }
            YarnResolution(name).apply { include(version) }
        },
    )
    // Ktor's JS client (ktor-client-core 3.6.2) pins ws 8.20.1, which has advisories fixed in 8.23.0.
    // Remove once Ktor's own pin reaches a fixed release.
    forceDeclaredVersion("ws")
    // remark-cli 12.0.1 and remark-validate-links 13.1.0 use unified-engine 11, whose glob and minimatch
    // have advisories that unified-engine 12 drops. Remove once both remark packages accept 12.
    forceDeclaredVersion("unified-engine")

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
    buildBeforeUp.set(false) // All services use prebuilt images.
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

@DisableCachingByDefault(because = "Checks live Docker processes")
abstract class LocalExpressSmoke : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @get:Input
    abstract val composeProject: Property<String>

    @TaskAction
    fun verifyCaddyHealthCheck() {
        // Compose run shares Express without publishing ports or using the developer's CA.
        val container = docker(
            "compose", "-p", composeProject.get(), "run", "--rm", "--no-deps", "-d",
            "-v", "/data", "-v", "/config", "caddy",
        )
        try {
            awaitHealthy(container)
            verifyProbeCleanup(container)
        } finally {
            docker("stop", container)
        }
    }

    private fun awaitHealthy(container: String) {
        repeat(40) {
            if (docker("inspect", "--format", "{{.State.Health.Status}}", container) == "healthy") return
            Thread.sleep(250)
        }
        error("Isolated Caddy did not become healthy")
    }

    private fun verifyProbeCleanup(container: String) {
        val test = docker(
            "inspect", "--format", "{{range .Config.Healthcheck.Test}}{{println .}}{{end}}", container,
        ).lines()
        check(test.first() == "CMD") { "Expected an exec-form Caddy health check" }
        val probe = test.drop(1).toTypedArray()
        val before = zombieCount(container)
        repeat(5) { docker("exec", container, *probe) }
        Thread.sleep(1000)
        val after = zombieCount(container)
        check(after <= before) { "Caddy health checks increased ssl_client zombies from $before to $after" }
        logger.lifecycle("Caddy ssl_client zombies before and after health checks: {} -> {}", before, after)
    }

    private fun zombieCount(container: String) = docker("exec", container, "ps", "-o", "stat,comm")
        .lineSequence()
        .count { it.startsWith("Z") && it.substringAfter(" ").trim() == "ssl_client" }

    private fun docker(vararg arguments: String): String {
        val output = ByteArrayOutputStream()
        execOperations.exec {
            commandLine("docker", *arguments)
            standardOutput = output
        }
        return output.toString(Charsets.UTF_8).trim()
    }
}

tasks.register<LocalExpressSmoke>("localExpressSmoke") {
    composeProject.set(dockerCompose.projectName)
    group = "verification"
    description = "Verifies local Express over HTTPS with the Caddy CA and checks Caddy health probe cleanup."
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
    doFirst {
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
    val testRunIdentifier = project.testRunIdentifier().map { it.value }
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
        dependsOn(gradle.includedBuild("coupling-plugins").task(":test"))
        dependsOn(project.getTasksByName("check", true).filterNot { it.project == this.project })
        finalizedBy(validateTestJsonl)
    }
    named<ComposeUp>("composeUp") {
        mustRunAfter(":libraries:repository:dynamo:composeUp")
        inputs.files(localStackRuntime)
    }
    named("composeDownForcedOnFailure") {
        if (providers.environmentVariable("GITHUB_ACTIONS").orNull == "true" &&
            providers.environmentVariable("RUNNER_OS").orNull == "Linux"
        ) {
            val listeners = providers.exec {
                commandLine("sudo", "-n", "ss", "-ltnp", "sport = :443")
            }
            val containers = providers.exec {
                commandLine("docker", "ps", "-a", "--format", "table {{.Names}}\t{{.Status}}\t{{.Ports}}")
            }
            doFirst {
                // Capture port ownership before Compose removes the failed stack.
                fun report(label: String, output: ExecOutput) {
                    try {
                        logger.lifecycle("{}\n{}", label, output.standardOutput.asText.get())
                    } catch (failure: Exception) {
                        logger.warn("Could not collect {}: {}", label, failure.message)
                    }
                }
                report("TCP listeners on port 443", listeners)
                report("Docker containers", containers)
            }
        }
    }
    "versionCatalogUpdate" {
        dependsOn("libraries:js-dependencies:ncuUpgrade")
        dependsOn(provider { gradle.includedBuilds.map { it.task(":versionCatalogUpdate") } })
    }
    release {
        finalizedBy(currentContributionData)
    }
}
