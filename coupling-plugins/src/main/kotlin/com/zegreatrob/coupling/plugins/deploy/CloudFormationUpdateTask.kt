package com.zegreatrob.coupling.plugins.deploy

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest
import java.util.HexFormat
import java.util.UUID
import javax.inject.Inject

@DisableCachingByDefault(because = "Updates an existing remote CloudFormation stack")
abstract class CloudFormationUpdateTask : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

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
    abstract val lambdaEnvironment: RegularFileProperty

    @get:Input
    abstract val stage: Property<String>

    @get:Input
    abstract val releaseVersion: Property<String>

    @get:Input
    abstract val stackName: Property<String>

    @get:Input
    abstract val pruneVersions: Property<Boolean>

    @TaskAction
    fun update() {
        check(System.getenv("GITHUB_ACTIONS") == "true" && System.getenv("GITHUB_REF") == "refs/heads/master") {
            "CloudFormation releases run through GitHub Actions on master."
        }
        val release = releaseVersion.get()
        check(release.isNotBlank() && "SNAPSHOT" !in release) { "A release version is required." }
        val assetUrls = releaseAssetUrls(release)
        val parameters = lambdaParameters(
            lambdaEnvironment.get().asFile.readText(),
            stageConfiguration.get().asFile.readText(),
            stage.get(),
            { name -> assetUrls[name] ?: System.getenv(name) },
        ) { name ->
            val result = aws(listOf("ssm", "get-parameter", "--name", name, "--with-decryption"), null)
            optionalDeploymentParameter(result, name)
        }
        val updated = updateCloudFormation(
            stackName.get(),
            archive.get().asFile,
            template.get().asFile.readText(),
            parameters,
            pruneVersions.get(),
            logger::lifecycle,
            ::aws,
        )
        logger.lifecycle(if (updated) "Updated ${stackName.get()}" else "No changes for ${stackName.get()}")
    }

    private fun aws(arguments: List<String>, input: String?): AwsDeploymentResult {
        val output = ByteArrayOutputStream()
        val errors = ByteArrayOutputStream()
        // The CLI opens its JSON input more than once. Use a private file for that invocation only.
        val requestFile = input?.let {
            Files.createTempFile("coupling-change-set-", ".json", PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
        }
        val result = try {
            val inputArguments = requestFile?.let {
                Files.writeString(it, checkNotNull(input))
                listOf("--cli-input-json", "file://${it.toAbsolutePath()}")
            }.orEmpty()
            execOperations.exec {
                commandLine(listOf("aws", "--no-cli-pager", "--no-cli-auto-prompt", "--output", "json") + arguments + inputArguments)
                standardOutput = output
                errorOutput = errors
                isIgnoreExitValue = true
            }
        } finally {
            requestFile?.let(Files::deleteIfExists)
        }
        return AwsDeploymentResult(result.exitValue, output.toString(Charsets.UTF_8), errors.toString(Charsets.UTF_8))
    }
}

internal fun releaseAssetUrls(version: String): Map<String, String> = mapOf(
    "CLIENT_URL" to "https://assets.zegreatrob.com/coupling/$version",
    "CLIENT_ASSETS_URL" to "https://assets.zegreatrob.com/coupling/shared",
    "CLI_URL" to "https://assets.zegreatrob.com/coupling-cli/$version",
)

internal data class AwsDeploymentResult(val exitCode: Int, val output: String, val errors: String = "")

internal fun optionalDeploymentParameter(result: AwsDeploymentResult, name: String): String? {
    if (result.exitCode != 0 && result.errors.contains("(ParameterNotFound) when calling the GetParameter operation")) {
        return null
    }
    check(result.exitCode == 0) { "Unable to read AWS SSM parameter $name." }
    return readAwsJson(result.output).at("/Parameter/Value").takeIf { it.isTextual }?.textValue()
        ?: error("Missing value in AWS SSM response for $name.")
}

internal fun updateCloudFormation(
    stack: String,
    archive: File,
    template: String,
    environment: Map<String, String>,
    pruneVersions: Boolean = false,
    report: (String) -> Unit = {},
    aws: (List<String>, String?) -> AwsDeploymentResult,
): Boolean {
    fun command(vararg arguments: String, input: String? = null): String {
        val result = aws(arguments.toList(), input)
        check(result.exitCode == 0) { "AWS ${arguments.take(3).joinToString(" ")} failed for $stack." }
        return result.output
    }

    val releaseTemplate = withLambdaConfigurationIdentity(template, environment)
    val functions = readAwsJson(releaseTemplate)["Resources"].filter {
        it.path("Type").asText() == "AWS::Lambda::Function"
    }.map { it.at("/Properties/FunctionName").asText() }
    fun stackVersions() = readAwsJson(command("cloudformation", "list-stack-resources", "--stack-name", stack))
        .required("StackResourceSummaries")
        .filter { it.path("ResourceType").asText() == "AWS::Lambda::Version" }
        .map { it.required("PhysicalResourceId").asText() }
    val previousVersions = if (pruneVersions) stackVersions() else emptyList()

    val bucketResponse = command(
        "cloudformation",
        "describe-stack-resource",
        "--stack-name",
        stack,
        "--logical-resource-id",
        "ServerlessDeploymentBucket",
    )
    val bucket = readAwsJson(bucketResponse).at("/StackResourceDetail/PhysicalResourceId").asText()
    check(bucket.isNotBlank()) { "Missing deployment bucket for $stack." }
    if (functions.isNotEmpty()) {
        val current = readAwsJson(command("cloudformation", "get-template", "--stack-name", stack)).required("TemplateBody")
        val parsed = if (current.isTextual) readAwsJson(current.textValue()) else current
        val legacyArchives = parsed.required("Resources")
            .filter { it.path("Type").asText() == "AWS::Lambda::Function" }
            .map { it.at("/Properties/Code/S3Key").asText() }
            .filter { it.startsWith("serverless/") }
            .toSet()
        legacyArchives.forEach { key ->
            val previousTemplate = key.substringBeforeLast("/") + "/compiled-cloudformation-template.json"
            command("s3api", "head-object", "--bucket", bucket, "--key", key)
            command("s3api", "head-object", "--bucket", bucket, "--key", previousTemplate)
        }
    }
    val sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(archive.readBytes()))
    val artifactKey = "cloudformation/$stack/$sha/coupling-server.zip"
    command("s3", "cp", archive.absolutePath, "s3://$bucket/$artifactKey")
    val request = ObjectMapper().createObjectNode()
        .put("StackName", stack)
        .put("ChangeSetName", "coupling-${UUID.randomUUID()}")
        .put("ChangeSetType", "UPDATE")
        .put("TemplateBody", releaseTemplate)
    request.putArray("Capabilities").add("CAPABILITY_NAMED_IAM")
    val parameters = request.putArray("Parameters")
    parameters.addObject().put("ParameterKey", "LambdaArtifactKey").put("ParameterValue", artifactKey)
    environment.forEach { (key, value) ->
        parameters.addObject().put("ParameterKey", "Environment${key.replace("_", "")}").put("ParameterValue", value)
    }
    val response = command("cloudformation", "create-change-set", input = request.toString())
    val changeSet = readAwsJson(response).required("Id").asText()
    val changeSetArgs = listOf("--stack-name", stack, "--change-set-name", changeSet)
    val wait = aws(listOf("cloudformation", "wait", "change-set-create-complete") + changeSetArgs, null)
    val review = command("cloudformation", "describe-change-set", *changeSetArgs.toTypedArray())
    val description = readAwsJson(review)
    if (description.path("Status").asText() == "FAILED" &&
        description.path("StatusReason").asText().startsWith("The submitted information didn't contain changes")
    ) {
        command("cloudformation", "delete-change-set", *changeSetArgs.toTypedArray())
        return false
    }
    check(wait.exitCode == 0 && description.path("ExecutionStatus").asText() == "AVAILABLE") {
        "Change set for $stack did not become available."
    }
    reportCloudFormationChanges(review, report)
    command("cloudformation", "execute-change-set", *changeSetArgs.toTypedArray())
    command("cloudformation", "wait", "stack-update-complete", "--stack-name", stack)
    if (pruneVersions) {
        val stackOwnedVersions = previousVersions + stackVersions()
        functions.forEach { function ->
            val versions = readAwsJson(command("lambda", "list-versions-by-function", "--function-name", function)).required("Versions")
            val aliases = readAwsJson(command("lambda", "list-aliases", "--function-name", function)).required("Aliases")
            val protected = stackOwnedVersions.filter { it.substringBeforeLast(":").substringAfterLast(":") == function }
                .map { it.substringAfterLast(":") }
                .toSet() + aliases.flatMap { alias ->
                listOf(alias.required("FunctionVersion").asText()) +
                    alias.at("/RoutingConfig/AdditionalVersionWeights").properties().map { it.key }
            }
            prunableLambdaVersions(versions.map { it.required("Version").asText() }, protected).forEach { version ->
                command("lambda", "delete-function", "--function-name", function, "--qualifier", version)
            }
        }
    }
    return true
}

private fun reportCloudFormationChanges(review: String, report: (String) -> Unit) {
    val changes = readAwsJson(review).required("Changes")
    check(changes.isArray && !changes.isEmpty) { "CloudFormation did not return resource changes to review." }
    changes.forEach { change ->
        val resource = change.required("ResourceChange")
        val type = resource.required("ResourceType").asText()
        val action = resource.required("Action").asText()
        val id = resource.required("LogicalResourceId").asText()
        report("CloudFormation change: $action $type $id. Replacement=${resource.path("Replacement").asText("unspecified")}.")
        reportCloudFormationDetails(resource, report)
    }
}

private fun reportCloudFormationDetails(resource: JsonNode, report: (String) -> Unit) {
    resource.path("Details").forEach { detail ->
        val target = detail.path("Target")
        val property = listOf("Attribute", "Name").mapNotNull { target.path(it).textValue() }.joinToString(".")
        val metadata = listOf(
            "path" to target.path("Path"),
            "recreation" to target.path("RequiresRecreation"),
            "evaluation" to detail.path("Evaluation"),
            "source" to detail.path("ChangeSource"),
            "cause" to detail.path("CausingEntity"),
        ).mapNotNull { (name, value) -> value.textValue()?.let { "$name=$it" } }
        report("CloudFormation detail: ${(listOf(property.ifEmpty { "unspecified property" }) + metadata).joinToString("; ")}.")
    }
}

private fun readAwsJson(output: String) = try {
    ObjectMapper().readTree(output)
} catch (_: com.fasterxml.jackson.core.JsonProcessingException) {
    error("AWS returned an invalid JSON response.")
}
