package com.zegreatrob.coupling.plugins

import com.zegreatrob.coupling.plugins.deploy.CloudFormationTemplateTask
import com.zegreatrob.coupling.plugins.deploy.CloudFormationUpdateTask
import com.zegreatrob.coupling.plugins.deploy.ServerlessConfigTask
import com.zegreatrob.coupling.plugins.deploy.releaseAssetUrls
import com.zegreatrob.coupling.plugins.js.NodeExec
import com.zegreatrob.coupling.plugins.js.setup
import com.zegreatrob.coupling.plugins.util.useServerlessAccessKey
import com.zegreatrob.tools.tagger.ReleaseVersion

plugins {
    id("com.zegreatrob.coupling.plugins.jstools")
}

kotlin {
    js {
        outputModuleName = "Coupling-deploy-${project.name}"
        nodejs()
    }
}

val serverProject: Project = project.project(":server")

val deployDir: Provider<Directory> = layout.buildDirectory.dir("deploy")
val snapshot = rootProject.version.toString().let { it.isBlank() || "SNAPSHOT" in it }
val serverlessPackageJson = rootProject.layout.projectDirectory.file("libraries/js-dependencies/package.json")

val defaultServerNodeMajor = providers.fileContents(rootProject.layout.projectDirectory.file(".env")).asText.map { contents ->
    Regex("(?m)^COUPLING_SERVER_NODE_MAJOR=([1-9][0-9]*)$").find(contents)?.groupValues?.get(1)
        ?: error("Set COUPLING_SERVER_NODE_MAJOR to a Node major in the root .env file")
}

tasks {
    val cloudFormationArchive = register<Zip>("cloudFormationArchive") {
        group = "deployment"
        description = "Packages the assembled server executable for Lambda."
        val executable = files(serverProject.layout.buildDirectory.dir("executable")).builtBy(":server:serverAssemble")
        from(executable) {
            into("build/executable")
        }
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
        destinationDirectory.set(deployDir.map { it.dir("cloudformation") })
        archiveFileName.set("coupling-server.zip")
    }
    val cloudFormationPackage = register<CloudFormationTemplateTask>("cloudFormationPackage") {
        group = "deployment"
        description = "Creates a local Lambda ZIP and CloudFormation template for the existing stack."
        val deployConfiguration = serverProject.layout.projectDirectory.dir("deploy")
        serverNodeMajor.set(defaultServerNodeMajor)
        archive.set(cloudFormationArchive.flatMap { it.archiveFile })
        template.set(deployConfiguration.file("cloudformation.json"))
        stageConfiguration.set(deployConfiguration.file("config.${project.name}.json"))
        persistencePolicy.set(deployConfiguration.file("dynamodb-iam.json"))
        lambdaEnvironment.set(deployConfiguration.file("lambda-environment.json"))
        stage.set(project.name)
        releaseVersion.set(rootProject.version.toString())
        outputFile.set(deployDir.map { it.file("cloudformation/template.json") })
    }

    val cloudFormationUpdate = register<CloudFormationUpdateTask>("cloudFormationUpdate") {
        group = "deployment"
        description = "Updates the existing CloudFormation stack from GitHub Actions."
        template.set(cloudFormationPackage.flatMap { it.outputFile })
        archive.set(cloudFormationArchive.flatMap { it.archiveFile })
        stageConfiguration.set(cloudFormationPackage.flatMap { it.stageConfiguration })
        lambdaEnvironment.set(cloudFormationPackage.flatMap { it.lambdaEnvironment })
        stage.set(cloudFormationPackage.flatMap { it.stage })
        releaseVersion.set(cloudFormationPackage.flatMap { it.releaseVersion })
        stackName.set(stage.map { "coupling-server-$it" })
        // Keep earlier releases available until recovery is verified.
        pruneVersions.set(false)
        enabled = !snapshot
        dependsOn(":release", ":client:uploadToS3")
    }

    val copyServerYml = register<ServerlessConfigTask>("copyServerYml") {
        group = "deployment"
        description = "Copies the Serverless configuration with the pinned framework version."
        serverNodeMajor.set(defaultServerNodeMajor)
        templateFile.set(serverProject.layout.projectDirectory.file("serverless.yml"))
        packageJsonFile.set(serverlessPackageJson)
        outputFile.set(deployDir.map { it.file("serverless.yml") })
    }
    val copyDeployConfigs = register<Copy>("copyDeployConfigs") {
        into(deployDir.map { it.dir("deploy") })
        from(serverProject.projectDir.resolve("deploy")) {
            exclude("cloudformation.json", "lambda-environment.json")
        }
    }
    val copyDeployResources = register<Copy>("copyDeployResources") {
        dependsOn(copyServerYml, copyDeployConfigs, ":server:assemble")
        into(layout.buildDirectory.dir("deploy/build/executable"))
        from(serverProject.layout.buildDirectory.dir("executable"))
    }

    fun NodeExec.configureServerless() {
        setup(project)
        useServerlessAccessKey()
        taskWorkingDirectory.set(deployDir)
        nodeCommand.set("serverless")
    }

    val serverlessPackage = register<NodeExec>("serverlessPackage") {
        configureServerless()
        val releaseVersion = rootProject.version
        val serverlessBuildDir = serverProject.layout.buildDirectory.dir("${project.name}/lambda-dist")
        environment(*releaseAssetUrls(releaseVersion.toString()).toList().toTypedArray())
        arguments.set(
            deployDir.zip(serverlessBuildDir) { directory, packageDirectory ->
                listOf(
                    "package",
                    "--verbose",
                    "--config",
                    directory.file("serverless.yml").asFile.absolutePath,
                    "--package",
                    packageDirectory.asFile.absolutePath,
                    "--stage",
                    project.name,
                )
            },
        )
        dependsOn(copyDeployResources, ":calculateVersion", ":server:serverlessWarmup")
    }

    val prune = register<NodeExec>("prune") {
        configureServerless()
        mustRunAfter(
            ":release",
            ":client:uploadToS3",
            ":server:check",
            ":e2e:check",
        )
        arguments.set(
            deployDir.map { directory ->
                listOf(
                    "prune",
                    "-n=10",
                    "--config",
                    directory.file("serverless.yml").asFile.absolutePath,
                    "--stage",
                    project.name,
                )
            },
        )
        dependsOn(copyDeployResources)
    }
    val serverlessDeploy = register<NodeExec>("serverlessDeploy") {
        configureServerless()
        mustRunAfter(
            ":release",
            ":client:uploadToS3",
            ":server:check",
            ":e2e:check",
        )
        dependsOn(prune)
        val serverlessBuildDir = serverProject.layout.buildDirectory.dir("${project.name}/lambda-dist")
        arguments.set(
            deployDir.zip(serverlessBuildDir) { directory, packageDirectory ->
                listOf(
                    "deploy",
                    "--config",
                    directory.file("serverless.yml").asFile.absolutePath,
                    "--package",
                    packageDirectory.asFile.absolutePath,
                    "--stage",
                    project.name,
                )
            },
        )
        dependsOn(":release", ":client:uploadToS3", serverlessPackage)
    }

    val deploy = register("deploy") {
        group = "deployment"
        description = "Deploys the configured release to the existing stack."
        dependsOn(cloudFormationUpdate)
    }
    project(":cli").tasks.matching { it.name == "uploadToS3" }.configureEach {
        mustRunAfter(deploy)
    }
    prune { mustRunAfter(serverlessPackage) }
    if (snapshot) {
        serverlessPackage { enabled = false }
        prune { enabled = false }
        serverlessDeploy { enabled = false }
    }
    rootProject
        .tasks
        .withType(ReleaseVersion::class.java)
        .named("release").configure {
            finalizedBy(deploy)
        }
}
