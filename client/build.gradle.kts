
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.zegreatrob.coupling.plugins.js.NodeExec
import com.zegreatrob.coupling.plugins.js.CacheableNodeExec
import com.zegreatrob.coupling.plugins.js.setup
import com.zegreatrob.coupling.plugins.deploy.S3SyncTask
import com.zegreatrob.coupling.plugins.util.localExpressRuntimeAttribute
import com.zegreatrob.tools.tagger.ReleaseVersion
import org.jetbrains.kotlin.gradle.dsl.JsModuleKind
import org.jetbrains.kotlin.gradle.targets.js.npm.npmProject
import org.jetbrains.kotlin.gradle.targets.js.yarn.yarn
import org.jmailen.gradle.kotlinter.tasks.FormatTask
import org.jmailen.gradle.kotlinter.tasks.LintTask
import java.nio.charset.StandardCharsets
import java.util.Base64

plugins {
    id("com.zegreatrob.jsmints.plugins.minreact")
    id("com.zegreatrob.coupling.plugins.jstools")
    id("com.zegreatrob.testmints.action-mint")
    kotlin("plugin.serialization")
    alias(libs.plugins.apollo)
    id("io.github.turansky.kfc.application")
    alias(libs.plugins.seskar)
}

kotlin {
    js {
        useEsModules()
        compilerOptions {
            target = "es2015"
            freeCompilerArgs.add("-Xcontext-parameters")
            moduleKind = JsModuleKind.MODULE_ES
        }
    }
    sourceSets {
        sourceSets { all { languageSettings.optIn("kotlin.js.ExperimentalWasmJsInterop") } }
        jsMain {
            resources.srcDir("src/jsMain/javascript")
            kotlin.srcDir("build/generated/ksp/js/jsMain/kotlin")
        }
        jsTest {
            kotlin.srcDir("build/generated/ksp/js/jsTest/kotlin")
        }
    }
}

apollo {
    service("service") {
        packageName.set("com.zegreatrob.coupling.client.gql")
        dependsOn(dependencies.project(":sdk"))
        generateSourcesDuringGradleSync.set(true)
    }
}

val jsRuntimeClasspath: Configuration = configurations.getByName("jsRuntimeClasspath")
val clientConfiguration: Configuration = configurations.create("clientConfiguration") {
    isCanBeConsumed = true
    isCanBeResolved = false
    attributes {
        attribute(Attribute.of("com.zegreatrob.executable", String::class.java), "client")
    }
}
val localExpressRuntime = configurations.create("localExpressRuntime") {
    isCanBeConsumed = true
    isCanBeResolved = false
    attributes.attribute(localExpressRuntimeAttribute, "directory")
}
val cdnLookupConfiguration: Configuration = configurations.create("cdnLookupConfiguration") {
    isCanBeConsumed = false
    isCanBeResolved = true
    attributes {
        attribute(Attribute.of("com.zegreatrob.executable", String::class.java), "cdnLookupConfiguration")
    }
}

dependencies {
    cdnLookupConfiguration(project(":scripts:cdn-lookup"))
    jsMainImplementation(project("components"))
    jsMainImplementation(project(":sdk"))
    jsMainImplementation(project(":libraries:model"))
    jsMainImplementation(project(":libraries:json"))
    jsMainImplementation(project(":libraries:action"))
    jsMainImplementation(project(":libraries:logging"))
    jsMainImplementation(project(":libraries:repository:core"))
    jsMainImplementation(project(":libraries:repository:memory"))
    jsMainImplementation(project(":libraries:kotlin-react-router-dom-legacy"))
    jsMainImplementation("com.zegreatrob.jsmints:minreact")
    jsMainImplementation("com.zegreatrob.jsmints:react-data-loader")
    jsMainImplementation("com.zegreatrob.testmints:action")
    jsMainImplementation("com.zegreatrob.testmints:action-async")
    jsMainImplementation("io.ktor:ktor-client-content-negotiation")
    jsMainImplementation("io.ktor:ktor-client-core")
    jsMainImplementation("io.ktor:ktor-serialization-kotlinx-json")
    jsMainImplementation("org.jetbrains.kotlin-wrappers:kotlin-emotion-styled")
    jsMainImplementation("org.jetbrains.kotlin-wrappers:kotlin-react-popper")
    jsMainImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-core")
    jsMainImplementation("org.jetbrains.kotlinx:kotlinx-datetime")
    jsMainImplementation("org.jetbrains.kotlinx:kotlinx-serialization-core")
    jsMainImplementation(npmConstrained("@auth0/auth0-react"))
    jsMainImplementation(npmConstrained("date-fns"))
    jsMainImplementation(npmConstrained("mobile-drag-drop"))
    jsMainImplementation(npmConstrained("favicons"))
    jsMainImplementation(npmConstrained("fitty"))
    jsMainImplementation(npmConstrained("react-dnd"))
    jsMainImplementation(npmConstrained("react-dnd-html5-backend"))
    jsMainImplementation(npmConstrained("react-use-websocket"))
    jsTestImplementation(npmConstrained("sonda"))
    jsMainImplementation(npmConstrained("vite-plugin-html"))

    jsTestImplementation(project(":libraries:stub-model"))
    jsTestImplementation(project(":libraries:test-action"))
    jsTestImplementation(project(":libraries:test-react"))
    jsTestImplementation(project(":libraries:test-logging"))
    jsTestImplementation("com.zegreatrob.testmints:async")
    jsTestImplementation("com.zegreatrob.testmints:minassert")
    jsTestImplementation("com.zegreatrob.testmints:minspy")
    jsTestImplementation("com.zegreatrob.testmints:standard")
    jsTestImplementation("org.jetbrains.kotlin:kotlin-test")
    jsTestImplementation("org.jetbrains.kotlin:kotlin-test-annotations-common")
}

rootProject.yarn.ignoreScriptsProperty = false

val clientReleaseVersion = rootProject.version.toString().takeIf {
    it.isNotBlank() && it != "0.0.0" && !it.contains("SNAPSHOT", ignoreCase = true)
} ?: "unknown"

tasks.withType<NodeExec>().configureEach {
    environment("COUPLING_CLIENT_VERSION", clientReleaseVersion)
}

tasks {
    val npmProjectDir = kotlin.js().compilations.named("main").flatMap { it.npmProject.dir }
    val cdnBuildOutput = npmProjectDir.map { it.file("cdn.json") }
    val settingsFile = layout.projectDirectory.file("cdn.settings.json")
    val copyCdnSettings = register<Copy>("copyCdnSettings") {
        description = "Moves CDN settings to npm project directory"
        dependsOn(":kotlinNpmInstall")
        from(settingsFile)
        into(npmProjectDir)
    }
    val lookupCdnUrls = register<CacheableNodeExec>("lookupCdnUrls") {
        description = "Captures CDN Urls for external dependencies"
        setup(project)
        this.npmProjectDir.set(npmProjectDir)
        dependsOn(cdnLookupConfiguration, "jsPublicPackageJson", ":kotlinNpmInstall", jsProcessResources)
        mustRunAfter(jsBrowserProductionVitePrepare)
        inputs.files(cdnLookupConfiguration)
        inputs.files(jsRuntimeClasspath)
        inputs.file(settingsFile)
        val cdnSettingsArguments = providers.fileContents(settingsFile).asText.map { settingsText ->
            val objectMapper = ObjectMapper()
            val settings = objectMapper.readTree(settingsText)
            val settingsImports = settings["imports"] ?: settings
            val emptyObject = objectMapper.createObjectNode()
            val lookupSettingsWrapped = objectMapper.createObjectNode().apply {
                set<JsonNode>("profiles", settings["profiles"] ?: emptyObject)
                set<JsonNode>("imports", settings["imports"] ?: emptyObject)
            }
            val lookupSettingsBase64 = Base64.getEncoder().encodeToString(
                lookupSettingsWrapped.toString().toByteArray(StandardCharsets.UTF_8),
            )
            listOf("--lookup-config-base64=$lookupSettingsBase64") + settingsImports.fieldNames().asSequence().toList()
        }
        arguments.set(cdnLookupConfiguration.elements.flatMap { lookupFiles ->
            cdnSettingsArguments.map { settingsArguments ->
                listOf(
                    "--no-warnings",
                    lookupFiles.single().asFile.absolutePath,
                ) + settingsArguments
            }
        })
        outputFile.set(cdnBuildOutput)
    }
    val projectResultPath = rootProject.layout.buildDirectory
        .file("test-output/${project.path}/results".replace(":", "/"))
    val copyCdnJsonToResultDirectory = register<Copy>("copyCdnJsonToResultDirectory") {
        description = "Moves CDN Json to test output results"
        mustRunAfter(check)
        from(cdnBuildOutput)
        into(projectResultPath)
    }
    named("collectResults") {
        dependsOn(copyCdnJsonToResultDirectory)
    }

    named("compileTestDevelopmentExecutableKotlinJs") {
        dependsOn(lookupCdnUrls)
    }
    compileProductionExecutableKotlinJs {}

    jsBrowserProductionVite {
        dependsOn(lookupCdnUrls, copyCdnSettings, jsProcessResources)
        mustRunAfter("components:jsNodeTest")
        inputs.file(cdnBuildOutput)
        inputs.file(project.layout.projectDirectory.file("vite.config.mjs"))
        inputs.dir(jsProcessResources.map { it.destinationDir })
        inputs.file(File(project.projectDir, "cdn.settings.json"))
        outputs.file(outputDirectory.file("client-vendor.js"))
        outputs.file(outputDirectory.file("client-kotlin.js"))
        outputs.file(outputDirectory.file("client-coupling-core.js"))
        outputs.file(outputDirectory.file("client-kotlinx.js"))
        outputs.file(outputDirectory.file("client-ktor.js"))
        outputs.cacheIf { true }
    }
    named("jsBrowserDevelopmentRun") {
        dependsOn(lookupCdnUrls, jsProcessResources)
    }

    val uploadToS3 = register<S3SyncTask>("uploadToS3") {
        description = "Publishes new version of client to S3"
        group = "deployment"
        dependsOn(jsBrowserProductionVite)
        if (("${rootProject.version}").run { contains("SNAPSHOT") || isBlank() }) {
            enabled = false
        }
        sourceDirectory.set(jsBrowserProductionVite.flatMap { it.outputDirectory })
        destination.set("s3://assets.zegreatrob.com/coupling/${rootProject.version}")
    }
    rootProject
        .tasks
        .withType(ReleaseVersion::class.java)
        .named("release")
        .configure {
            finalizedBy(uploadToS3)
        }

    named("jsBrowserTest") {
        outputs.cacheIf { true }
    }
}

tasks {
    withType<FormatTask> {
        dependsOn("kspKotlinJs")
    }
    withType<LintTask> {
        dependsOn("kspKotlinJs")
    }
}

artifacts {
    add(localExpressRuntime.name, tasks.jsBrowserProductionVite.flatMap { it.outputDirectory })
    add(clientConfiguration.name, tasks.compileProductionExecutableKotlinJs.map { it.destinationDirectory }) {
        builtBy(tasks.compileProductionExecutableKotlinJs)
    }
    add(clientConfiguration.name, tasks.jsBrowserProductionVite.map { it.outputDirectory }) {
        builtBy(tasks.jsBrowserProductionVite, tasks.jsBrowserProductionVitePrepare)
    }
}
