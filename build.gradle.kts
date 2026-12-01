
import com.avast.gradle.dockercompose.tasks.ComposeUp
import com.zegreatrob.coupling.plugins.testlogging.readAttributionCoverage
import com.zegreatrob.coupling.plugins.testlogging.registerTestLogCliTask
import com.zegreatrob.coupling.plugins.util.AwsParameters
import com.zegreatrob.coupling.plugins.util.fetchAwsSsmParameter
import com.zegreatrob.coupling.plugins.util.fetchAwsSsmParameters
import com.zegreatrob.coupling.plugins.util.localExpressRuntimeAttribute
import com.zegreatrob.coupling.plugins.util.localExpressSelection
import com.zegreatrob.coupling.plugins.util.localExpressSuites
import com.zegreatrob.tools.dashboard.CollectJUnitCounts
import com.zegreatrob.tools.dashboard.WriteDashboardTestSummary
import org.gradle.api.tasks.testing.AbstractTestTask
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

val localExpressProject = "coupling-local-express"
val localExpressComposeFile = "docker-compose.local-express.yml"
dockerCompose {
    setProjectName("Coupling-root")
    tcpPortsToIgnoreWhenWaiting.set(listOf(5555))
    startedServices.set(listOf("serverless", "caddy", "dynamo"))
    containerLogToDir.set(project.file("build/test-output/containers-logs"))
    waitForTcpPorts.set(false)
    waitAfterHealthyStateProbeFailure.set(Duration.ofMillis(100))
    nested("localExpress").apply {
        setProjectName(localExpressProject)
        useComposeFiles.set(listOf(localExpressComposeFile))
        startedServices.empty()
        containerLogToDir.set(project.file("build/test-output/local-express-containers-logs"))
        waitForHealthyStateTimeout.set(Duration.ofSeconds(90))
        removeVolumes.set(false)
        // The plugin shares environment settings between startup and teardown.
        val requests = gradle.startParameter.taskNames
        val teardownOnly = requests.isNotEmpty() && requests.all {
            it.removePrefix(":") in setOf("localExpressComposeDown", "localExpressComposeDownForced")
        }
        if (!teardownOnly) {
            environment.put("STRIPE_PUBLISHABLE_KEY", providers.fetchAwsSsmParameter("/prerelease/stripe_pk"))
            environment.put("STRIPE_SECRET_KEY", providers.fetchAwsSsmParameter("/prerelease/stripe_sk"))
        }
    }
    nested("caddy").apply {
        setProjectName("Coupling-root")
        startedServices.set(listOf("caddy"))
        waitForTcpPorts.set(false)
    }
    if (gradle.startParameter.taskNames.any { !it.startsWith(":deploy:dashboard:") }) {
        val awsParams = providers.fetchAwsSsmParameters()
        environment.put("SERVERLESS_ACCESS_KEY", awsParams.map(AwsParameters::serverlessAccessKey))
        environment.put("STRIPE_PUBLISHABLE_KEY", awsParams.map(AwsParameters::stripePublishableKey))
        environment.put("STRIPE_SECRET_KEY", awsParams.map(AwsParameters::stripeSecretKey))
    }
}

val localExpressRuntime = configurations.create("localExpressRuntime") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
    attributes.attribute(localExpressRuntimeAttribute, "directory")
}
dependencies {
    localExpressRuntime(project(":server"))
    localExpressRuntime(project(":client"))
}

tasks.named<ComposeUp>("localExpressComposeUp") {
    inputs.files(localExpressRuntime)
}
tasks.register("localExpressSmoke") {
    group = "verification"
    description = "Verifies the HTTPS health endpoint is served by the local Express experiment."
    dependsOn("localExpressComposeUp")
    val localExpressCa = "${System.getenv("HOME")}/caddy_data_local_express/caddy/pki/authorities/local/root.crt"
    val runner = providers.exec {
        commandLine(
            "curl", "--cacert", localExpressCa, "--fail", "--silent", "--show-error",
            "--max-time", "10", "--output", "/dev/null", "--write-out", "%header{x-coupling-runner}",
            "https://localhost/api/health",
        )
    }.standardOutput.asText
    doLast {
        val observed = runner.get().trim()
        check(observed == "express-local") { "Expected the local Express runner at https://localhost, found '${observed.ifEmpty { "no runner header" }}'." }
        logger.lifecycle("Coupling test backend: $observed")
    }
}
tasks.register("couplingTestBackend") {
    group = "verification"
    description = "Starts the backend selected for server-dependent test suites."
    // flatMap makes the chosen startup task this provider's producer; a mapped task path would add no dependency.
    dependsOn(project.localExpressSelection().flatMap { selected -> tasks.named(if (selected) "localExpressSmoke" else "composeUp") })
}
tasks.register("couplingTestCertificateAuthority") {
    group = "verification"
    description = "Starts the Caddy instance whose local CA the selected test backend uses."
    dependsOn(project.localExpressSelection().flatMap { selected -> tasks.named(if (selected) "localExpressComposeUp" else "caddyComposeUp") })
}
tasks.register("localExpressTest") {
    group = "verification"
    description = "Runs all server-dependent test suites with -PcouplingLocalExpress."
    // Each suite reads the selection through :couplingTestBackend, which rejects this task without the flag.
    dependsOn(localExpressSuites)
}

tagger {
    releaseBranch = "master"
    githubReleaseEnabled.set(true)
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
        dependsOn(gradle.includedBuild("coupling-plugins").task(":test"))
        dependsOn(project.getTasksByName("check", true).filterNot { it.project == this.project })
        finalizedBy(validateTestJsonl)
    }
    named<ComposeUp>("composeUp") {
        mustRunAfter("caddyComposeUp", "libraries:repository:dynamo:composeUp")
        dependsOn(":server:buildImage")
    }
    "versionCatalogUpdate" {
        dependsOn("libraries:js-dependencies:ncuUpgrade")
        dependsOn(provider { gradle.includedBuilds.map { it.task(":versionCatalogUpdate") } })
    }
    release {
        finalizedBy(currentContributionData)
    }
}
