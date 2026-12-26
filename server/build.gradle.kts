import com.zegreatrob.coupling.plugins.js.npmConstrained
import com.zegreatrob.coupling.plugins.js.NodeExec
import com.zegreatrob.coupling.plugins.js.CacheableNodeExec
import com.zegreatrob.coupling.plugins.js.setup
import com.zegreatrob.coupling.plugins.util.localStackRuntimeAttribute
import org.jetbrains.kotlin.gradle.targets.js.npm.npmProject

plugins {
    id("com.zegreatrob.coupling.plugins.jstools")
    kotlin("plugin.serialization")
}

kotlin {
    js {
        nodejs()
        useEsModules()
        compilerOptions { target = "es2015" }
    }
    sourceSets {
        all { languageSettings.optIn("kotlin.js.ExperimentalWasmJsInterop") }
        getByName("jsMain") {
            resources.srcDir("src/jsMain/javascript")
        }
    }
}

val appConfiguration: Configuration = configurations.create("appConfiguration") {
    isCanBeConsumed = true
    isCanBeResolved = false
    attributes {
        attribute(Attribute.of("com.zegreatrob.executable", String::class.java), "server")
    }
}
val localStackRuntime = configurations.create("localStackRuntime") {
    isCanBeConsumed = true
    isCanBeResolved = false
    attributes.attribute(localStackRuntimeAttribute, "directory")
}

kotlin.sourceSets.jsMain {
    dependencies {
        npmConstrained("@aws-sdk/client-apigatewaymanagementapi")
        npmConstrained("@aws-sdk/client-lambda")
        npmConstrained("@graphql-tools/schema")
        npmConstrained("@graphql-tools/stitch")
        npmConstrained("compression")
        npmConstrained("express")
        npmConstrained("express-jwt")
        npmConstrained("fs-extra")
        npmConstrained("graphql")
        npmConstrained("jose")
        npmConstrained("jwks-rsa")
        npmConstrained("lru-memoizer")
        npmConstrained("on-finished")
        npmConstrained("parse5")
        npmConstrained("parse5-html-rewriting-stream")
        npmConstrained("serverless-http")
        npmConstrained("stripe")
    }
}

kotlin.sourceSets.jsTest {
    dependencies {
        npmConstrained("webpack-cli")
    }
}

dependencies {
    jsMainImplementation(project("actionz"))
    jsMainImplementation(project("cache-repository"))
    jsMainImplementation(project("discord"))
    jsMainImplementation(project("secret"))
    jsMainImplementation(project("slack"))
    jsMainImplementation(project(":libraries:json"))
    jsMainImplementation(project(":libraries:logging"))
    jsMainImplementation(project(":libraries:repository:dynamo"))
    jsMainImplementation(project(":libraries:repository:memory"))
    jsMainImplementation("com.zegreatrob.jsmints:minjson")
    jsMainImplementation("io.github.oshai:kotlin-logging")
    jsMainImplementation("io.ktor:ktor-client-logging")
    jsMainImplementation("org.jetbrains.kotlin-wrappers:kotlin-node")
    jsMainImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-core")
    jsMainImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json")

    jsTestImplementation(project(":libraries:stub-model"))
    jsTestImplementation(kotlin("test"))
    jsTestImplementation("com.zegreatrob.testmints:async")
    jsTestImplementation("com.zegreatrob.testmints:minassert")
    jsTestImplementation("com.zegreatrob.testmints:standard")
}

tasks {
    val cleanBuild = register<Delete>("cleanBuild") {
        setDelete(file("build"))
    }
    clean {
        dependsOn(cleanBuild)
    }

    val serverCompile = register<CacheableNodeExec>("serverCompile") {
        dependsOn(
            "jsPackageJson",
            ":kotlinNpmInstall",
            compileKotlinJs,
            jsProcessResources,
            compileProductionExecutableKotlinJs,
            jsProductionExecutableCompileSync,
            "jsProductionExecutableCompileSync",
        )
        mustRunAfter(clean, ":kotlinStoreYarnLock")
        inputs.files(jsProductionExecutableCompileSync.map { it.outputs.files })
        inputs.dir(jsProcessResources.map { it.destinationDir.path })
        inputs.file(compileProductionExecutableKotlinJs.map { compileTask ->
            compileTask.destinationDirectory.file(compileTask.compilerOptions.moduleName.map { "$it.mjs" })
        })
        inputs.file(rootProject.layout.projectDirectory.file("kotlin-js-store/yarn.lock"))
        inputs.file(file("webpack.config.js"))
        inputs.dir("public")
        outputs.dir(file("build/webpack-output"))
        val compilationName = "main"
        val compilation = kotlin.js().compilations.named(compilationName)

        inputs.file(compilation.map { it.npmProject.packageJsonFile })

        setup(project)
        nodeModulesDir.set(compilation.flatMap { it.npmProject.nodeModulesDir })
        npmProjectDir.set(compilation.flatMap { it.npmProject.dir })

        nodeCommand.set("webpack")
        arguments.set(listOf("--config", project.projectDir.resolve("webpack.config.js").absolutePath))
        environment("NODE_ENV" to "production")
        taskWorkingDirectory.set(rootProject.layout.buildDirectory.dir("js/packages/Coupling-server"))
    }

    register<NodeExec>("serverStats") {
        setup(project)
        dependsOn(compileKotlinJs, jsProcessResources, compileProductionExecutableKotlinJs)
        mustRunAfter(clean)

        nodeCommand.set("webpack")
        arguments.set(listOf(
            "--config",
            project.projectDir.resolve("webpack.config.js").absolutePath,
            "--profile",
            "--json=${rootDir.absolutePath}/compilation-stats.json"
        ))
        environment("NODE_ENV" to "production")
        taskWorkingDirectory.set(rootProject.layout.buildDirectory.dir("js/packages/Coupling-server"))
    }

    val copyServerIcons = register<Copy>("copyServerIcons") {
        from("public")
        into("build/executable/public")
    }

    val copyServerViews = register<Copy>("copyServerViews") {
        from("views")
        into("build/executable/views")
    }

    val copyServerExecutable = register<Sync>("copyServerExecutable") {
        from(serverCompile.map { it.outputs.files })
        preserve {
            include("public/**", "views/**")
        }
        into("build/executable")
    }

    val copyServerResources = register("copyServerResources") {
        dependsOn(copyServerIcons, copyServerViews)
    }

    val serverAssemble = register("serverAssemble") {
        dependsOn(copyServerResources, copyServerExecutable)
    }

    assemble {
        dependsOn(serverAssemble)
    }

    val testPackagedPages = register<NodeExec>("testPackagedPages") {
        group = "verification"
        description = "Checks application and pinned widget delivery through the packaged Express application"
        setup(project)
        val tests = layout.projectDirectory.dir("src/packedTest/js")
        inputs.files(copyServerExecutable, copyServerIcons, copyServerViews)
        inputs.files(tests, layout.projectDirectory.file("deploy/config.local.json"))
        arguments.set(listOf("--test", tests.asFile.absolutePath + "/*.test.mjs"))
    }
    check { dependsOn(testPackagedPages) }

    register("start") {
        group = "application"
        description = "Starts the local Express stack and verifies HTTPS readiness."
        dependsOn(":localExpressSmoke")
    }

}

artifacts {
    add(localStackRuntime.name, layout.buildDirectory.dir("executable")) {
        builtBy(tasks.named("serverAssemble"))
    }
    add(appConfiguration.name, tasks.compileKotlinJs.map { compileTask ->
        compileTask.destinationDirectory.file(compileTask.compilerOptions.moduleName.map { "$it.js" })
    }) {
        builtBy(tasks.compileKotlinJs)
    }
    add(appConfiguration.name, file("build/executable")) {
        builtBy("serverAssemble")
    }
}
