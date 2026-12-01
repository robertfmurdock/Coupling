import com.zegreatrob.coupling.plugins.js.NodeExec
import com.zegreatrob.coupling.plugins.js.CacheableNodeExec
import com.zegreatrob.coupling.plugins.js.setup
import com.zegreatrob.coupling.plugins.util.useServerlessAccessKey
import com.zegreatrob.coupling.plugins.util.localExpressRuntimeAttribute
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
val localExpressRuntime = configurations.create("localExpressRuntime") {
    isCanBeConsumed = true
    isCanBeResolved = false
    attributes.attribute(localExpressRuntimeAttribute, "directory")
}

val clientConfiguration: Configuration = configurations.create("clientConfiguration") {
    isCanBeConsumed = false
    isCanBeResolved = true
    attributes {
        attribute(Attribute.of("com.zegreatrob.executable", String::class.java), "client")
    }
}

dependencies {
    clientConfiguration(project(":client"))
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
    jsMainImplementation(npmConstrained("@aws-sdk/client-apigatewaymanagementapi"))
    jsMainImplementation(npmConstrained("@aws-sdk/client-lambda"))
    jsMainImplementation(npmConstrained("@graphql-tools/schema"))
    jsMainImplementation(npmConstrained("@graphql-tools/stitch"))
    jsMainImplementation(npmConstrained("compression"))
    jsMainImplementation(npmConstrained("express"))
    jsMainImplementation(npmConstrained("express-jwt"))
    jsMainImplementation(npmConstrained("fs-extra"))
    jsMainImplementation(npmConstrained("graphql"))
    jsMainImplementation(npmConstrained("jose"))
    jsMainImplementation(npmConstrained("jwks-rsa"))
    jsMainImplementation(npmConstrained("lru-memoizer"))
    jsMainImplementation(npmConstrained("on-finished"))
    jsMainImplementation(npmConstrained("parse5"))
    jsMainImplementation(npmConstrained("parse5-html-rewriting-stream"))
    jsMainImplementation(npmConstrained("stripe"))
    jsMainImplementation(npmConstrained("ws"))

    jsTestImplementation(project(":libraries:stub-model"))
    jsTestImplementation(kotlin("test"))
    jsTestImplementation("com.zegreatrob.testmints:async")
    jsTestImplementation("com.zegreatrob.testmints:minassert")
    jsTestImplementation("com.zegreatrob.testmints:standard")
    jsTestImplementation(npmConstrained("serverless"))
    jsTestImplementation(npmConstrained("serverless-http"))
    jsTestImplementation(npmConstrained("serverless-offline"))
    jsTestImplementation(npmConstrained("serverless-offline-ssm"))
    jsTestImplementation(npmConstrained("webpack-cli"))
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

    val copyServerExecutable = register<Copy>("copyServerExecutable") {
        dependsOn(serverCompile)
        from("build/webpack-output")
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

    register<NodeExec>("start") {
        dependsOn(assemble, clientConfiguration, compileKotlinJs)
        arguments.set(listOf(project.relativePath("startup")))
        environment("NODE_ENV", "production")
    }

    val prepareDockerData = register<Copy>("prepareDockerData") {
        dependsOn(assemble, compileKotlinJs)
        from("build") {
            include("executable/**")
        }
        from(project.projectDir) {
            include("Dockerfile", "serverless.yml", "deploy/**")
        }
        from(project("base").projectDir) {
            include("package.json", "package-lock.json")
        }

        destinationDir = file("build/docker-data")
    }

    register<Exec>("buildImage") {
        dependsOn(
            prepareDockerData,
            ":server:base:pullImage"
        )
        commandLine(
            "docker build --tag ghcr.io/robertfmurdock/coupling-serverless:latest build/docker-data"
                .split(" ")
        )
    }
    register<NodeExec>("serverlessStart") {
        useServerlessAccessKey()
        dependsOn(assemble, clientConfiguration, jsTest, compileKotlinJs)
        setup(project)
        val serverlessConfigFile = project.relativePath("serverless.yml")
        nodeCommand.set("serverless")
        arguments.set(listOf("offline", "--config", serverlessConfigFile, "start"))
        environment("NODE_ENV", "production")
        environment(
            "LAMBDA_ENDPOINT" to "http://localhost:3002",
            "WEBSOCKET_HOST" to "localhost:3001",
            "NODE_TLS_REJECT_UNAUTHORIZED" to 0
        )
    }

    register<NodeExec>("serverlessWarmup") {
        setup(project)
        nodeCommand.set("serverless")
        arguments.set(listOf("--version"))
        taskWorkingDirectory.set(rootProject.layout.projectDirectory)
    }

}

artifacts {
    add(localExpressRuntime.name, layout.buildDirectory.dir("executable")) {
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
