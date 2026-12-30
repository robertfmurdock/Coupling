import com.zegreatrob.coupling.plugins.js.npmConstrained
import com.fasterxml.jackson.databind.ObjectMapper
import com.zegreatrob.coupling.plugins.js.CacheableNodeExec
import com.zegreatrob.coupling.plugins.js.NodeExec
import com.zegreatrob.coupling.plugins.js.setup
import com.zegreatrob.coupling.plugins.deploy.ClientPublicationTask
import com.zegreatrob.coupling.plugins.deploy.clientReleaseVersion
import com.zegreatrob.coupling.plugins.deploy.isClientRelease
import com.zegreatrob.coupling.plugins.util.localStackRuntimeAttribute
import com.zegreatrob.tools.tagger.ReleaseVersion
import org.jetbrains.kotlin.gradle.dsl.JsModuleKind
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrLink
import org.jetbrains.kotlin.gradle.targets.js.npm.npmProject
import org.jetbrains.kotlin.gradle.targets.js.yarn.yarn
import org.jmailen.gradle.kotlinter.tasks.FormatTask
import org.jmailen.gradle.kotlinter.tasks.LintTask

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
        compilations.named("main") {
            compileTaskProvider.configure {
                // Apollo-generated queries use scalar typealiases annotated with @Serializable(with = ...).
                compilerOptions.freeCompilerArgs.add("-Xwarning-level=SERIALIZABLE_WITH_ON_TYPE_HAS_NO_EFFECT:disabled")
            }
        }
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

val cdnBuildOutput: Provider<RegularFile> = layout.buildDirectory.file("cdn/cdn.json")

bundlerEnvironment {
    set("CDN_JSON_PATH", cdnBuildOutput.get().asFile.absolutePath)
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
val localStackRuntime = configurations.create("localStackRuntime") {
    isCanBeConsumed = true
    isCanBeResolved = false
    attributes.attribute(localStackRuntimeAttribute, "directory")
}
val cdnLookupConfiguration: Configuration = configurations.create("cdnLookupConfiguration") {
    isCanBeConsumed = false
    isCanBeResolved = true
    attributes {
        attribute(Attribute.of("com.zegreatrob.executable", String::class.java), "cdnLookupConfiguration")
    }
}

kotlin.sourceSets.jsMain {
    dependencies {
        npmConstrained("@auth0/auth0-react")
        npmConstrained("date-fns")
        npmConstrained("mobile-drag-drop")
        npmConstrained("favicons")
        npmConstrained("fitty")
        npmConstrained("react-dnd")
        npmConstrained("react-dnd-html5-backend")
        npmConstrained("react-use-websocket")
        npmConstrained("vite-plugin-html")
    }
}

kotlin.sourceSets.jsTest {
    dependencies {
        npmConstrained("sonda")
        npmConstrained("@continuous-excellence/ze-great-dashboard-tools")
        npmConstrained("yaml")
        npmConstrained("jsdom")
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
    jsMainImplementation("org.jetbrains.kotlin-wrappers:kotlin-floating-ui-react-dom")
    jsMainImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-core")
    jsMainImplementation("org.jetbrains.kotlinx:kotlinx-datetime")
    jsMainImplementation("org.jetbrains.kotlinx:kotlinx-serialization-core")

    jsTestImplementation(project(":libraries:stub-model"))
    jsTestImplementation("com.zegreatrob.jsmints:playwright")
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

val clientReleaseVersion = clientReleaseVersion(rootProject.version.toString())

bundlerEnvironment {
    set("COUPLING_CLIENT_VERSION", clientReleaseVersion)
}

tasks {
    val viteOutput = jsBrowserProductionVite.flatMap { it.outputDirectory }
    val widgetDirectory = layout.buildDirectory.dir("widgets/current-pairs")
    val packageCurrentPairsWidget = register<NodeExec>("packageCurrentPairsWidget") {
        group = "build"
        description = "Builds the pinned dashboard package for review and publication"
        setup(project)
        dependsOn(":kotlinNodeJsSetup")
        val sources = layout.projectDirectory.dir("widget")
        taskWorkingDirectory.set(sources)
        inputs.files(sources.files("security.txt", "package.mjs", "page.mjs"))
        inputs.dir(viteOutput)
        outputs.dir(widgetDirectory)
        arguments.set(widgetDirectory.zip(viteOutput) { out, vite ->
            listOf("package.mjs", out.asFile.absolutePath, vite.asFile.absolutePath, clientReleaseVersion)
        })
    }

    val contributorsPackage = layout.buildDirectory.dir("widgets/contributors")
    val packageContributorsWidget = register<NodeExec>("packageContributorsWidget") {
        group = "build"
        description = "Packages the contributor module for a Dashboard build panel"
        setup(project)
        dependsOn(":kotlinNodeJsSetup")
        val sources = layout.projectDirectory.dir("widget")
        taskWorkingDirectory.set(sources)
        inputs.files(sources.files("contributors.mjs", "contributors.txt"))
        inputs.file(layout.projectDirectory.file("src/jsMain/resources/images/overlay.png"))
        inputs.dir(viteOutput)
        outputs.dir(contributorsPackage)
        val base = providers.gradleProperty("contributorsWidgetBase").orElse("https://coupling.zegreatrob.com/widgets/contributors/$clientReleaseVersion/")
        arguments.set(contributorsPackage.zip(viteOutput) { out, vite ->
            listOf("contributors.mjs", out.asFile.absolutePath, vite.asFile.absolutePath)
        }.zip(base) { args, url -> args + url })
    }

    val testCurrentPairsWidget = register<NodeExec>("testCurrentPairsWidget") {
        group = "verification"
        description = "Exercises the Current Pairs and contributor packages in Dashboard Tools and Chromium"
        setup(project)
        dependsOn(":kotlinNpmInstall")
        taskWorkingDirectory.set(layout.projectDirectory.dir("widget"))
        arguments.set(listOf("--test", "current-pairs.test.mjs", "package.test.mjs", "contributors.test.mjs"))
        inputs.files(packageCurrentPairsWidget, packageContributorsWidget)
        inputs.dir(viteOutput)
        inputs.files(fileTree("widget") { include("*.test.mjs") })
        environment("VITE_ASSETS", viteOutput.get().dir("assets").asFile.absolutePath)
        environment("CONTRIBUTORS_DIRECTORY", contributorsPackage.get().asFile.absolutePath)
        environment("WIDGET_DIRECTORY", widgetDirectory.get().asFile.absolutePath)
        dependsOn(":e2e:installPlaywrightBrowser")
        val board = rootProject.layout.projectDirectory.file("deploy/dashboard/board.yaml")
        inputs.file(board)
        environment("DASHBOARD_BOARD", board.asFile.absolutePath)
        environment("PLAYWRIGHT_BROWSER", providers.gradleProperty("playwrightBrowser").orElse("chromium").get())
    }
    check { dependsOn(testCurrentPairsWidget) }

    val npmProjectDir = kotlin.js().compilations.named("main").flatMap { it.npmProject.dir }
    val settingsFile = layout.projectDirectory.file("vite/cdn.settings.json")
    val lookupCdnUrls = register<CacheableNodeExec>("lookupCdnUrls") {
        description = "Captures CDN Urls for external dependencies"
        setup(project)
        this.npmProjectDir.set(npmProjectDir)
        dependsOn(cdnLookupConfiguration, "jsPublicPackageJson", ":kotlinNpmInstall", jsProcessResources)
        inputs.files(cdnLookupConfiguration)
        inputs.files(jsRuntimeClasspath)
        inputs.file(settingsFile)
        val cdnSettingsArguments = providers.fileContents(settingsFile).asText.map { settingsText ->
            val imports = ObjectMapper().readTree(settingsText)["imports"]
            imports.fieldNames().asSequence().toList()
        }
        arguments.set(cdnLookupConfiguration.elements.flatMap { lookupFiles ->
            cdnSettingsArguments.map { settingsArguments ->
                listOf(
                    "--no-warnings",
                    lookupFiles.single().asFile.absolutePath,
                    "--config",
                    settingsFile.asFile.absolutePath,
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

    named<KotlinJsIrLink>("compileTestDevelopmentExecutableKotlinJs") {
        // KFC patches VOID in per-file output. BigInt avoids the boxed Long cycle during Number initialization in Webpack.
        // https://youtrack.jetbrains.com/issue/KT-92360
        // TODO(KT-92360): Remove this test-only flag when :client:jsBrowserTest --rerun passes without it.
        compilerOptions.freeCompilerArgs.add("-Xes-long-as-bigint")
        dependsOn(lookupCdnUrls)
    }
    compileProductionExecutableKotlinJs {}

    jsBrowserProductionVite {
        mustRunAfter("components:jsNodeTest")
        inputs.file(lookupCdnUrls.flatMap { it.outputFile })
        inputs.file(project.layout.projectDirectory.file("vite/vite.config.mjs"))
        inputs.dir(jsProcessResources.map { it.destinationDir })
        inputs.file(settingsFile)
        inputs.property("clientReleaseVersion", clientReleaseVersion)
        val expectedVersionScript = "window['clientVersion'] = \"$clientReleaseVersion\";"
        val builtIndex = outputDirectory.file("index.html")
        doLast {
            check(builtIndex.get().asFile.readText().contains(expectedVersionScript)) {
                "Built index.html does not declare $expectedVersionScript"
            }
        }
        outputs.file(outputDirectory.file("client-vendor.js"))
        outputs.file(outputDirectory.file("client-kotlin.js"))
        outputs.file(outputDirectory.file("client-coupling-core.js"))
        outputs.file(outputDirectory.file("client-kotlinx.js"))
        outputs.file(outputDirectory.file("client-ktor.js"))
    }
    jsViteDev {
        inputs.file(lookupCdnUrls.flatMap { it.outputFile })
        inputs.dir(jsProcessResources.map { it.destinationDir })
    }

    val uploadToS3 = register<ClientPublicationTask>("uploadToS3") {
        description = "Publishes new version of client to S3"
        group = "deployment"
        enabled = isClientRelease(rootProject.version.toString())
        sourceDirectory.set(jsBrowserProductionVite.flatMap { it.outputDirectory })
        currentPairsDirectory.set(packageCurrentPairsWidget.map { widgetDirectory.get() })
        contributorsDirectory.set(packageContributorsWidget.map { contributorsPackage.get() })
        bucket.set("assets.zegreatrob.com")
        version.set(clientReleaseVersion)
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
    add(localStackRuntime.name, tasks.jsBrowserProductionVite.flatMap { it.outputDirectory })
    add(clientConfiguration.name, tasks.compileProductionExecutableKotlinJs.map { it.destinationDirectory }) {
        builtBy(tasks.compileProductionExecutableKotlinJs)
    }
    add(clientConfiguration.name, tasks.jsBrowserProductionVite.map { it.outputDirectory }) {
        builtBy(tasks.jsBrowserProductionVite, tasks.jsBrowserProductionVitePrepare)
    }
}
