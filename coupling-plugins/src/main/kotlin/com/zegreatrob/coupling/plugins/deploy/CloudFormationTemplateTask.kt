package com.zegreatrob.coupling.plugins.deploy

import com.fasterxml.jackson.databind.ObjectMapper
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.security.MessageDigest
import java.util.Base64
import java.util.HexFormat

@CacheableTask
abstract class CloudFormationTemplateTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val template: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val archive: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val stageConfiguration: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val persistencePolicy: RegularFileProperty

    @get:Input
    abstract val stage: Property<String>

    @get:Input
    abstract val releaseVersion: Property<String>

    @get:OutputFile
    abstract val outputFile: RegularFileProperty

    @TaskAction
    fun render() {
        val output = outputFile.get().asFile
        output.parentFile.mkdirs()
        output.writeText(
            renderCloudFormation(
                template.get().asFile.readText(),
                archive.get().asFile.readBytes(),
                stageConfiguration.get().asFile.readText(),
                persistencePolicy.get().asFile.readText(),
                stage.get(),
                releaseVersion.get(),
            ),
        )
    }
}

internal fun renderCloudFormation(
    template: String,
    archive: ByteArray,
    stageConfiguration: String,
    persistencePolicy: String,
    stage: String,
    releaseVersion: String,
): String {
    val json = ObjectMapper()
    val configuration = json.readTree(stageConfiguration)
    val prefix = configuration.required("DYNAMO_PREFIX").asText()
    val socketDeploymentId = configuration.required("WEBSOCKET_DEPLOYMENT_LOGICAL_ID").asText()
    require(stage.matches(Regex("[a-zA-Z0-9-]+"))) { "Invalid CloudFormation stage name" }
    require(socketDeploymentId.matches(Regex("[a-zA-Z][a-zA-Z0-9]*"))) {
        "Invalid WebSocket deployment logical ID for $stage"
    }
    require(prefix.matches(Regex("[a-zA-Z0-9_.-]*"))) { "Invalid DynamoDB prefix for $stage" }
    val codeSha = Base64.getEncoder().encodeToString(sha256(archive))
    val policy = json.readTree(
        persistencePolicy
            .replace("\${self:provider.environment.DYNAMO_PREFIX}", prefix)
            .replace("\${sls:stage}", stage),
    ).at("/role/statements")
    val releaseId = HexFormat.of().formatHex(
        sha256(listOf(releaseVersion, stage, codeSha, template, policy.toString()).joinToString("\u0000").toByteArray()),
    )
    val rendered = template
        .replace("@STAGE@", stage)
        .replace("@SOCKET_DEPLOYMENT_LOGICAL_ID@", socketDeploymentId)
        .replace("@RELEASE@", releaseId)
        .replace("@CODE_SHA@", codeSha)
        .replace("\"@PERSISTENCE_POLICY@\"", policy.joinToString(","))
    return json.writerWithDefaultPrettyPrinter().writeValueAsString(json.readTree(rendered)) + "\n"
}

private fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
