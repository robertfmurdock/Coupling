import com.zegreatrob.coupling.plugins.js.npmConstrained
import com.zegreatrob.coupling.plugins.js.NpmPackTask
import org.jetbrains.kotlin.gradle.targets.js.npm.tasks.KotlinPackageJsonTask
import com.zegreatrob.coupling.plugins.js.NodeExec
import com.zegreatrob.coupling.plugins.js.setup
import org.apache.tools.ant.filters.ReplaceTokens
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsExec
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrLink
import org.jetbrains.kotlin.gradle.targets.js.npm.npmProject
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("com.zegreatrob.coupling.plugins.jstools")
    kotlin("plugin.serialization")
}
val cdnLookupPackageVersion = rootProject.version.toString()
    .takeUnless { it.isBlank() || it == "unspecified" }
    ?: "0.0.0"

kotlin {
    val npmVersion = cdnLookupPackageVersion
    js {
        useEsModules()
        nodejs {
            binaries.executable()
            testTask {
                useMocha { timeout = "400s" }
                environment("COUPLING_VERSION", rootProject.version.let { if (it == "unspecified") "0.0.0" else "$it" })
            }
        }
        compilations {
            "main" {
                packageJson {
                    name = "@continuous-excellence/cdn-lookup"
                    version = npmVersion
                    customField("description", "Generate pinned CDN URLs for installed npm packages.")
                    customField("files", listOf("kotlin"))
                    customField("author", "rob@continuousexcellence.io")
                    customField("license", "MIT")
                    customField("keywords", arrayOf("cdn", "dependencies", "esm", "imports"))
                    customField("bin", mapOf("cdn-lookup" to "kotlin/bin/cdn-lookup"))
                    customField("homepage", "https://github.com/robertfmurdock/Coupling")
                    customField("repository", "git+https://github.com/robertfmurdock/Coupling.git")
                }
            }
        }
    }
}

kotlin.sourceSets.jsMain {
    dependencies {
        npmConstrained("resolve-pkg")
        npmConstrained("read-pkg-up")
    }
}

kotlin.sourceSets.jsTest {
    dependencies {
        npmConstrained("@auth0/auth0-react")
        npmConstrained("react-router")
    }
}

dependencies {
    jsMainImplementation("com.github.ajalt.clikt:clikt")
    jsMainImplementation("io.ktor:ktor-client-content-negotiation")
    jsMainImplementation("io.ktor:ktor-client-core")
    jsMainImplementation("io.ktor:ktor-client-encoding")
    jsMainImplementation("io.ktor:ktor-client-logging")
    jsMainImplementation("io.ktor:ktor-serialization-kotlinx-json")
    jsMainImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json")
    jsMainImplementation("org.jetbrains.kotlin-wrappers:kotlin-node")

    jsTestImplementation(kotlin("test"))
    jsTestImplementation("com.zegreatrob.testmints:standard")
    jsTestImplementation("com.zegreatrob.testmints:async")
    jsTestImplementation("com.zegreatrob.testmints:minassert")
    jsTestImplementation("org.jetbrains.kotlin-wrappers:kotlin-react")
    jsTestImplementation("org.jetbrains.kotlin-wrappers:kotlin-react-dom")
}

val cdnLookupConfiguration: Configuration = configurations.create("cdnLookupConfiguration") {
    isCanBeConsumed = true
    isCanBeResolved = false
    attributes {
        attribute(Attribute.of("com.zegreatrob.executable", String::class.java), "cdnLookupConfiguration")
    }
}

val outputFile: String? = project.findProperty("outputFile")?.toString()

tasks {
    val npmProjectDir = kotlin.js().compilations.named("main").flatMap { it.npmProject.dir }
    withType<KotlinPackageJsonTask>().configureEach {
        inputs.property("cdnLookupVersion", cdnLookupPackageVersion)
    }
    val stagedPackage = layout.buildDirectory.dir("npm-package")
    val stageCdnLookupPackage = register<Sync>("stageCdnLookupPackage") {
        dependsOn("jsPackageJson", "jsProductionExecutableCompileSync")
        from(npmProjectDir) { include("package.json", "kotlin/**") }
        from(layout.projectDirectory.file("README.md"))
        into(stagedPackage)
    }
    val cdnLookupNpmPack = register<NpmPackTask>("cdnLookupNpmPack") {
        dependsOn(stageCdnLookupPackage)
        packageDirectory.set(stagedPackage)
        archiveFile.set(layout.buildDirectory.file("distributions/cdn-lookup.tgz"))
        packageVersion.set(cdnLookupPackageVersion)
    }

    named("jsNodeProductionRun", NodeJsExec::class) {
        this.args("react")
        outputFile?.let {
            standardOutput = file("${System.getProperty("user.dir")}/$it").outputStream()
        }
    }

    val packedExecutableSmokeTest = register("packedExecutableSmokeTest", NodeExec::class) {
        setup(project)
        val archive = cdnLookupNpmPack.flatMap { it.archiveFile }
        val fixture = layout.buildDirectory.dir("packed-executable-smoke-test")
        inputs.file(archive)
        inputs.file("src/packedTest/js/packed-executable-smoke-test.mjs")
        outputs.dir(fixture)
        arguments.set(archive.zip(fixture) { archiveFile, fixtureDirectory -> listOf(
            layout.projectDirectory.file("src/packedTest/js/packed-executable-smoke-test.mjs").asFile.absolutePath,
            archiveFile.asFile.absolutePath,
            fixtureDirectory.asFile.absolutePath,
        ) })
    }

    check { dependsOn(packedExecutableSmokeTest) }

    listOf("dryRunCdnLookupPublication" to true, "publishCdnLookup" to false).forEach { (taskName, dryRun) ->
        register<Exec>(taskName) {
            group = "publishing"
            description = if (dryRun) "Previews npm publication" else "Publishes the verified CDN lookup tarball"
            dependsOn(packedExecutableSmokeTest)
            val archive = cdnLookupNpmPack.flatMap { it.archiveFile }
            inputs.file(archive)
            val releaseVersion = cdnLookupPackageVersion
            doFirst {
                check(releaseVersion != "0.0.0" && !releaseVersion.endsWith("-SNAPSHOT", ignoreCase = true)) {
                    "Set a release version with -Pversion before running npm publication."
                }
                commandLine(
                    listOf("npm", "publish", archive.get().asFile.absolutePath, "--access", "public") +
                        if (dryRun) listOf("--dry-run") else emptyList(),
                )
            }
        }
    }

    val generatedDirectory = project.layout.buildDirectory.dir("generated-sources/templates/kotlin/main")
    val copyTemplates = register<Copy>("copyTemplates") {
        inputs.property("version", cdnLookupPackageVersion)
        filteringCharset = "UTF-8"
        from(project.projectDir.resolve("src/jsMain/templates")) {
            filter<ReplaceTokens>("tokens" to mapOf("CDN_LOOKUP_VERSION" to cdnLookupPackageVersion))
        }
        into(generatedDirectory)
    }
    withType<KotlinCompile> {
        dependsOn(copyTemplates)
    }
    kotlin.sourceSets {
        jsMain { kotlin.srcDir(copyTemplates) }
    }
}

artifacts {
    val npmProjectDir = kotlin.js().compilations.named("main").flatMap { it.npmProject.dir }
    val moduleName = tasks.named("compileProductionExecutableKotlinJs", KotlinJsIrLink::class)
        .flatMap { it.compilerOptions.moduleName }
    val executable = npmProjectDir.zip(moduleName) { directory, name ->
        directory.file("kotlin/$name.mjs")
    }
    add(cdnLookupConfiguration.name, executable) {
        builtBy(tasks.named("jsProductionExecutableCompileSync"))
    }
}
