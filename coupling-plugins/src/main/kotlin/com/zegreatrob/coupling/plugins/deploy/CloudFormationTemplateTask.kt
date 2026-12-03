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

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val lambdaEnvironment: RegularFileProperty

    @get:Input
    abstract val stage: Property<String>

    @get:Input
    abstract val releaseVersion: Property<String>

    @get:Input
    abstract val serverNodeMajor: Property<String>

    @get:OutputFile
    abstract val outputFile: RegularFileProperty

    @TaskAction
    fun render() {
        val configuration = stageConfiguration.get().asFile.readText()
        val stageName = stage.get()
        val rendered = renderCloudFormation(
            template.get().asFile.readText(),
            archive.get().asFile.readBytes(),
            configuration,
            persistencePolicy.get().asFile.readText(),
            stageName,
            releaseVersion.get(),
            serverNodeMajor.get(),
        )
        // External inputs are resolved by release, so local packaging exercises only the declared sources.
        val keys = lambdaParameters(lambdaEnvironment.get().asFile.readText(), configuration, stageName, { "" }, { "" }).keys
        verifyLambdaEnvironment(rendered, keys)
        val output = outputFile.get().asFile
        output.parentFile.mkdirs()
        output.writeText(rendered)
    }
}

internal fun renderCloudFormation(
    template: String,
    archive: ByteArray,
    stageConfiguration: String,
    persistencePolicy: String,
    stage: String,
    releaseVersion: String,
    serverNodeMajor: String,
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
    val runtimeTemplate = template.replace("@SERVER_NODE_MAJOR@", serverNodeMajor)
    val releaseId = HexFormat.of().formatHex(
        sha256(listOf(releaseVersion, stage, codeSha, runtimeTemplate, policy.toString()).joinToString("\u0000").toByteArray()),
    )
    val rendered = runtimeTemplate
        .replace("@STAGE@", stage)
        .replace("@SOCKET_DEPLOYMENT_LOGICAL_ID@", socketDeploymentId)
        .replace("@RELEASE@", releaseId)
        .replace("@CODE_SHA@", codeSha)
        .replace("\"@PERSISTENCE_POLICY@\"", policy.joinToString(","))
    return json.writerWithDefaultPrettyPrinter().writeValueAsString(json.readTree(rendered)) + "\n"
}

private fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

private fun verifyLambdaEnvironment(template: String, declaredKeys: Set<String>) {
    val resources = ObjectMapper().readTree(template).required("Resources")
    resources.properties().filter { (_, resource) -> resource["Type"].asText() == "AWS::Lambda::Function" }
        .forEach { (function, resource) ->
            val keys = resource.at("/Properties/Environment/Variables").properties().map { it.key }.toSet()
            check(keys == declaredKeys) {
                "Lambda environment source mismatch for $function. Missing: ${keys - declaredKeys}. Extra: ${declaredKeys - keys}."
            }
        }
}
