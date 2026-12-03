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
    val currentTemplate = if (functions.isNotEmpty()) {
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
        parsed
    } else {
        null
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
    try {
        verifyCloudFormationChanges(review, report, currentTemplate, readAwsJson(releaseTemplate))
    } catch (rejection: IllegalStateException) {
        try {
            command("cloudformation", "delete-change-set", *changeSetArgs.toTypedArray())
        } catch (cleanupFailure: IllegalStateException) {
            rejection.addSuppressed(cleanupFailure)
        }
        throw rejection
    }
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

private fun verifyCloudFormationChanges(review: String, report: (String) -> Unit, currentTemplate: JsonNode?, proposedTemplate: JsonNode) {
    val changes = readAwsJson(review).required("Changes")
    check(changes.isArray && !changes.isEmpty) { "CloudFormation did not return resource changes to review." }
    val rejected = changes.mapNotNull { change ->
        val resource = change.required("ResourceChange")
        val type = resource.required("ResourceType").asText()
        val action = resource.required("Action").asText()
        val id = resource.required("LogicalResourceId").asText()
        val referenceChange = expectedLambdaReferenceChange(type, id)
        val endpointDependency = expectedRestEndpointDependency(type, id)
        val expected = when {
            endpointDependency != null && isExpectedRestEndpointDependencyChange(resource, action, endpointDependency, currentTemplate, proposedTemplate) -> true

            referenceChange != null && isExpectedLambdaReferenceChange(resource, action, referenceChange, currentTemplate, proposedTemplate) -> true

            type == "AWS::ApiGateway::RestApi" && id == "ApiGatewayRestApi" ->
                isExpectedRestEndpointChange(resource, action, currentTemplate, proposedTemplate)

            type == "AWS::Lambda::Version" -> "LambdaVersion" in id && action in setOf("Add", "Remove")

            type == "AWS::ApiGateway::Deployment" -> id.startsWith("ApiGatewayDeployment") && action in setOf("Add", "Remove")

            type == "AWS::Lambda::Function" -> action == "Modify" && resource.path("Replacement").asText() == "False" &&
                resource.path("Scope").map { it.asText() } == listOf("Properties") &&
                resource.path("Details").all { detail -> detail.at("/Target/Name").asText() in setOf("Code", "Environment", "Runtime") } &&
                currentTemplate?.at("/Resources/$id/Properties/FunctionName") == proposedTemplate.at("/Resources/$id/Properties/FunctionName")

            else -> false
        }
        if (expected) {
            report("CloudFormation change: $action $type $id.")
            null
        } else {
            reportRejectedChange(resource, "$action $type $id", report)
            "Unexpected CloudFormation change: $action $type $id."
        }
    }
    check(rejected.isEmpty()) { rejected.joinToString(" ") }
}

private data class ExpectedRestEndpointDependency(val property: String, val source: String, val cause: String)

private fun expectedRestEndpointDependency(type: String, id: String): ExpectedRestEndpointDependency? = when (type to id) {
    "AWS::ApiGateway::Method" to "ApiGatewayMethodAny" ->
        ExpectedRestEndpointDependency("ResourceId", "ResourceAttribute", "ApiGatewayRestApi.RootResourceId")

    "AWS::ApiGateway::Resource" to "ApiGatewayResourceProxyVar" ->
        ExpectedRestEndpointDependency("ParentId", "ResourceAttribute", "ApiGatewayRestApi.RootResourceId")

    "AWS::ApiGateway::Method" to "ApiGatewayMethodProxyVarAny" ->
        ExpectedRestEndpointDependency("ResourceId", "ResourceReference", "ApiGatewayResourceProxyVar")

    else -> null
}

private fun isExpectedRestEndpointDependencyChange(
    resource: JsonNode,
    action: String,
    expected: ExpectedRestEndpointDependency,
    currentTemplate: JsonNode?,
    proposedTemplate: JsonNode,
): Boolean {
    if (action != "Modify" || resource.path("Replacement").asText() != "Conditional" || resource.path("Scope").map { it.asText() } != listOf("Properties")) return false
    val id = resource.path("LogicalResourceId").asText()
    val details = resource.path("Details")
    val hasLambdaIntegration = resource.path("ResourceType").asText() == "AWS::ApiGateway::Method"
    if (!details.isArray || currentTemplate == null) return false
    if (details.size() != (if (hasLambdaIntegration) 2 else 1)) return false
    val currentProperties = currentTemplate.at("/Resources/$id/Properties")
    val proposedProperties = proposedTemplate.at("/Resources/$id/Properties")
    val dependencyDetail = details.singleOrNull { detail ->
        detail.at("/Target/Attribute").asText() == "Properties" &&
            detail.at("/Target/Name").asText() == expected.property &&
            detail.at("/Target/RequiresRecreation").asText() == "Always" &&
            detail.path("Evaluation").asText() == "Dynamic" &&
            detail.path("ChangeSource").asText() == expected.source &&
            detail.path("CausingEntity").asText() == expected.cause
    } ?: return false
    val integrationDetail = if (hasLambdaIntegration) {
        details.singleOrNull { detail ->
            detail != dependencyDetail &&
                detail.at("/Target/Attribute").asText() == "Properties" &&
                detail.at("/Target/Name").asText() == "Integration" &&
                detail.at("/Target/RequiresRecreation").asText() == "Never" &&
                detail.path("Evaluation").asText() == "Dynamic" &&
                detail.path("ChangeSource").asText() == "ResourceAttribute" &&
                detail.path("CausingEntity").asText() == "ApiLambdaFunction.Arn"
        } ?: return false
    } else null
    return currentTemplate.at("/Resources/$id/Type").asText() == resource.path("ResourceType").asText() &&
        currentProperties.isObject && currentProperties == proposedProperties &&
        dependencyDetail.isObject && (integrationDetail == null || integrationDetail.isObject)
}

private fun reportRejectedChange(resource: JsonNode, change: String, report: (String) -> Unit) {
    report("Rejected CloudFormation change: $change. Replacement=${resource.path("Replacement").asText("unspecified")}.")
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

private fun isExpectedRestEndpointChange(resource: JsonNode, action: String, currentTemplate: JsonNode?, proposedTemplate: JsonNode): Boolean {
    if (action != "Modify" || resource.path("Replacement").asText() != "False" || resource.path("Scope").map { it.asText() } != listOf("Properties")) return false
    val endpointProperty = "DisableExecuteApiEndpoint"
    val details = resource.path("Details")
    val detail = details.singleOrNull() ?: return false
    val path = "/Resources/ApiGatewayRestApi/Properties"
    val current = currentTemplate?.at(path) ?: return false
    val proposed = proposedTemplate.at(path)
    return detail.at("/Target/Attribute").asText() == "Properties" &&
        detail.at("/Target/Name").asText() == endpointProperty &&
        current.isObject &&
        !current.path(endpointProperty).asBoolean() &&
        proposed.path(endpointProperty).booleanValue() &&
        current.properties().filterNot { it.key == endpointProperty }.toSet() ==
        proposed.properties().filterNot { it.key == endpointProperty }.toSet()
}

private data class ExpectedLambdaReferenceChange(val property: String, val function: String, val replacement: String, val recreation: String)

private fun expectedLambdaReferenceChange(type: String, id: String): ExpectedLambdaReferenceChange? = when (type to id) {
    "AWS::ApiGateway::Method" to "ApiGatewayMethodAny",
    "AWS::ApiGateway::Method" to "ApiGatewayMethodProxyVarAny",
    -> ExpectedLambdaReferenceChange("Integration", "ApiLambdaFunction", "False", "Never")

    "AWS::Lambda::Permission" to "ApiLambdaPermissionApiGateway" -> ExpectedLambdaReferenceChange("FunctionName", "ApiLambdaFunction", "Conditional", "Always")

    "AWS::Lambda::Permission" to "ConnectHandlerLambdaPermissionWebsockets" -> ExpectedLambdaReferenceChange("FunctionName", "ConnectHandlerLambdaFunction", "Conditional", "Always")

    "AWS::Lambda::Permission" to "DisconnectHandlerLambdaPermissionWebsockets" -> ExpectedLambdaReferenceChange("FunctionName", "DisconnectHandlerLambdaFunction", "Conditional", "Always")

    "AWS::Lambda::Permission" to "MessageHandlerLambdaPermissionWebsockets" -> ExpectedLambdaReferenceChange("FunctionName", "MessageHandlerLambdaFunction", "Conditional", "Always")

    "AWS::ApiGatewayV2::Integration" to "ConnectHandlerWebsocketsIntegration" -> ExpectedLambdaReferenceChange("IntegrationUri", "ConnectHandlerLambdaFunction", "False", "Never")

    "AWS::ApiGatewayV2::Integration" to "DisconnectHandlerWebsocketsIntegration" -> ExpectedLambdaReferenceChange("IntegrationUri", "DisconnectHandlerLambdaFunction", "False", "Never")

    "AWS::ApiGatewayV2::Integration" to "MessageHandlerWebsocketsIntegration" -> ExpectedLambdaReferenceChange("IntegrationUri", "MessageHandlerLambdaFunction", "False", "Never")

    "AWS::IAM::Policy" to "NotifyConnectInvocationPolicy" -> ExpectedLambdaReferenceChange("PolicyDocument", "NotifyConnectLambdaFunction", "False", "Never")

    else -> null
}

private fun isExpectedLambdaReferenceChange(resource: JsonNode, action: String, expected: ExpectedLambdaReferenceChange, currentTemplate: JsonNode?, proposedTemplate: JsonNode): Boolean {
    if (action != "Modify" || resource.path("Replacement").asText() != expected.replacement || resource.path("Scope").map { it.asText() } != listOf("Properties")) return false
    val details = resource.path("Details")
    if (!details.isArray || details.size() != 1) return false
    val detail = details.single()
    val id = resource.path("LogicalResourceId").asText()
    return currentTemplate != null &&
        currentTemplate.at("/Resources/$id/Type").asText() == resource.path("ResourceType").asText() &&
        currentTemplate.at("/Resources/$id/Properties") == proposedTemplate.at("/Resources/$id/Properties") &&
        currentTemplate.at("/Resources/${expected.function}/Properties/FunctionName") == proposedTemplate.at("/Resources/${expected.function}/Properties/FunctionName") &&
        detail.at("/Target/Attribute").asText() == "Properties" &&
        detail.at("/Target/Name").asText() == expected.property &&
        detail.at("/Target/RequiresRecreation").asText() == expected.recreation &&
        detail.path("Evaluation").asText() == "Dynamic" &&
        detail.path("ChangeSource").asText() == "ResourceAttribute" &&
        detail.path("CausingEntity").asText() == "${expected.function}.Arn"
}

private fun readAwsJson(output: String) = try {
    ObjectMapper().readTree(output)
} catch (_: com.fasterxml.jackson.core.JsonProcessingException) {
    error("AWS returned an invalid JSON response.")
}
