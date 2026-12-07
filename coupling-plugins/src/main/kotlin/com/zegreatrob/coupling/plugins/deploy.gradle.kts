package com.zegreatrob.coupling.plugins

import com.zegreatrob.coupling.plugins.deploy.CloudFormationTemplateTask
import com.zegreatrob.coupling.plugins.deploy.CloudFormationUpdateTask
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
        pruneVersions.set(true)
        enabled = !snapshot
        dependsOn(":release", ":client:uploadToS3")
    }

    val deploy = register("deploy") {
        group = "deployment"
        description = "Deploys the configured release to the existing stack."
        dependsOn(cloudFormationUpdate)
    }
    project(":cli").tasks.matching { it.name == "uploadToS3" }.configureEach {
        mustRunAfter(deploy)
    }
    rootProject
        .tasks
        .withType(ReleaseVersion::class.java)
        .named("release").configure {
            finalizedBy(deploy)
        }
}
