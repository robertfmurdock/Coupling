package com.zegreatrob.coupling.plugins.deploy

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import com.zegreatrob.testmints.setup
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CloudFormationReleaseInputsTest {
    @Test
    fun `accepts an absent parameter reported by SSM`() = setup(object {
        val response = AwsDeploymentResult(254, "", "An error occurred (ParameterNotFound) when calling the GetParameter operation")
    }) exercise {
        optionalDeploymentParameter(
            response,
            "/optional",
        )
    } verify { value -> assertNull(value) }

    @Test
    fun `preserves the returned string`() = setup(object {
        val response = AwsDeploymentResult(0, """{"Parameter":{"Name":"/example","Value":"a,b = c"}}""")
    }) exercise {
        optionalDeploymentParameter(
            response,
            "/example",
        )
    } verify { value -> assertEquals("a,b = c", value) }

    @Test
    fun `rejects an access failure instead of falling back`() = setup(object {
        val response = AwsDeploymentResult(254, "", "AccessDeniedException")
    }) exercise {
        assertFailsWith<IllegalStateException> {
            optionalDeploymentParameter(response, "/example")
        }
    } verify { failure -> assertEquals("Unable to read AWS SSM parameter /example.", failure.message) }
}

class CloudFormationUpdateTest {
    private val archive = File("../server/serverless.yml")
    private val stack = "coupling-server-preview"
    private val template = """{"Resources":{}}"""

    @Test
    fun `executes updates for unchanged resources that reference changing Lambda code`() = setup(object {
        val template = lambdaReferenceTemplate()
        val aws = RecordingAws(
            changes = listOf(
                lambdaReferenceChange("AWS::ApiGateway::Method", "ApiGatewayMethodAny", "Integration", "ApiLambdaFunction", "False", "Never"),
                lambdaReferenceChange("AWS::ApiGateway::Method", "ApiGatewayMethodProxyVarAny", "Integration", "ApiLambdaFunction", "False", "Never"),
                lambdaReferenceChange("AWS::Lambda::Permission", "ApiLambdaPermissionApiGateway", "FunctionName", "ApiLambdaFunction", "Conditional", "Always"),
                lambdaReferenceChange("AWS::Lambda::Permission", "ConnectHandlerLambdaPermissionWebsockets", "FunctionName", "ConnectHandlerLambdaFunction", "Conditional", "Always"),
                lambdaReferenceChange("AWS::ApiGatewayV2::Integration", "ConnectHandlerWebsocketsIntegration", "IntegrationUri", "ConnectHandlerLambdaFunction", "False", "Never"),
                lambdaReferenceChange("AWS::Lambda::Permission", "DisconnectHandlerLambdaPermissionWebsockets", "FunctionName", "DisconnectHandlerLambdaFunction", "Conditional", "Always"),
                lambdaReferenceChange("AWS::ApiGatewayV2::Integration", "DisconnectHandlerWebsocketsIntegration", "IntegrationUri", "DisconnectHandlerLambdaFunction", "False", "Never"),
                lambdaReferenceChange("AWS::Lambda::Permission", "MessageHandlerLambdaPermissionWebsockets", "FunctionName", "MessageHandlerLambdaFunction", "Conditional", "Always"),
                lambdaReferenceChange("AWS::ApiGatewayV2::Integration", "MessageHandlerWebsocketsIntegration", "IntegrationUri", "MessageHandlerLambdaFunction", "False", "Never"),
                lambdaReferenceChange("AWS::IAM::Policy", "NotifyConnectInvocationPolicy", "PolicyDocument", "NotifyConnectLambdaFunction", "False", "Never"),
            ),
            currentTemplate = template,
        )
    }) exercise {
        updateCloudFormation(stack, archive, template, emptyMap(), aws = aws::invoke)
    } verify { updated ->
        assertTrue(updated)
        assertTrue(aws.calls.any { it.operation == "execute-change-set" })
    }

    @Test
    fun `accepts only unchanged API Gateway references affected by disabling the default endpoint`() = setup(object {
        val currentTemplate = restEndpointDependencyTemplate(disabled = false)
        val template = restEndpointDependencyTemplate(disabled = true)
        val aws = RecordingAws(
            changes = listOf(
                restEndpointChange("AWS::ApiGateway::RestApi", "ApiGatewayRestApi", "DisableExecuteApiEndpoint", "ResourceAttribute", "ApiGatewayRestApi.DisableExecuteApiEndpoint", "Never", "False"),
                restEndpointChange("AWS::ApiGateway::Method", "ApiGatewayMethodAny", "ResourceId", "ResourceAttribute", "ApiGatewayRestApi.RootResourceId", "Always", "Conditional"),
                restEndpointChange("AWS::ApiGateway::Resource", "ApiGatewayResourceProxyVar", "ParentId", "ResourceAttribute", "ApiGatewayRestApi.RootResourceId", "Always", "Conditional"),
                restEndpointChange("AWS::ApiGateway::Method", "ApiGatewayMethodProxyVarAny", "ResourceId", "ResourceReference", "ApiGatewayResourceProxyVar", "Always", "Conditional"),
            ),
            currentTemplate = currentTemplate,
        )
    }) exercise {
        updateCloudFormation(stack, archive, template, emptyMap(), aws = aws::invoke)
    } verify { updated ->
        assertTrue(updated)
        assertTrue(aws.calls.any { it.operation == "execute-change-set" })
    }

    @Test
    fun `blocks an API Gateway reference change that also changes a method property`() = setup(object {
        val currentTemplate = restEndpointDependencyTemplate(disabled = false)
        val template = ObjectMapper().readTree(currentTemplate).let { proposed ->
            (proposed.at("/Resources/ApiGatewayMethodAny/Properties") as ObjectNode).put("HttpMethod", "GET")
            ObjectMapper().writeValueAsString(proposed)
        }
        val aws = RecordingAws(
            restEndpointChange("AWS::ApiGateway::Method", "ApiGatewayMethodAny", "ResourceId", "ResourceAttribute", "ApiGatewayRestApi.RootResourceId", "Always", "Conditional"),
            currentTemplate = currentTemplate,
        )
    }) exercise {
        assertFailsWith<IllegalStateException> { updateCloudFormation(stack, archive, template, emptyMap(), aws = aws::invoke) }
    } verify { failure ->
        verifyRejected(failure, aws, "Modify AWS::ApiGateway::Method ApiGatewayMethodAny")
    }

    @Test
    fun `reports every rejected change before deleting the change set`() = setup(object {
        val aws = RecordingAws(
            changes = listOf(
                """{"Action":"Modify","ResourceType":"AWS::ApiGateway::Method","LogicalResourceId":"ApiGatewayMethodAny",
               "PhysicalResourceId":"existing-method","Replacement":"False","Scope":["Properties"],
               "Details":[{"Target":{"Attribute":"Properties","Name":"Integration","RequiresRecreation":"Never","AfterValue":"synthetic-sensitive-value"},
               "Evaluation":"Dynamic","ChangeSource":"ResourceAttribute","CausingEntity":"OtherLambdaFunction.Arn"}]}""",
                """{"Action":"Remove","ResourceType":"AWS::ApiGateway::RestApi","LogicalResourceId":"ApiGatewayRestApi"}""",
            ),
            currentTemplate = lambdaReferenceTemplate(),
        )
        val template = lambdaReferenceTemplate()
        val reports = mutableListOf<Pair<String, String>>()
    }) exercise {
        assertFailsWith<IllegalStateException> {
            updateCloudFormation(stack, archive, template, emptyMap(), report = { reports.add(aws.calls.last().operation to it) }, aws = aws::invoke)
        }
    } verify { failure ->
        assertEquals(
            "Unexpected CloudFormation change: Modify AWS::ApiGateway::Method ApiGatewayMethodAny. " +
                "Unexpected CloudFormation change: Remove AWS::ApiGateway::RestApi ApiGatewayRestApi.",
            failure.message,
        )
        assertEquals("delete-change-set", aws.calls.last().operation)
        assertFalse(aws.calls.any { it.operation == "execute-change-set" })
        assertEquals(
            listOf(
                "describe-change-set" to "Rejected CloudFormation change: Modify AWS::ApiGateway::Method ApiGatewayMethodAny. Replacement=False.",
                "describe-change-set" to "CloudFormation detail: Properties.Integration; recreation=Never; evaluation=Dynamic; source=ResourceAttribute; cause=OtherLambdaFunction.Arn.",
                "describe-change-set" to "Rejected CloudFormation change: Remove AWS::ApiGateway::RestApi ApiGatewayRestApi. Replacement=unspecified.",
            ),
            reports,
        )
    }

    @Test
    fun `blocks a dependent property change even when CloudFormation reports a Lambda reference`() = setup(object {
        val currentTemplate = lambdaReferenceTemplate()
        val template = (ObjectMapper().readTree(currentTemplate) as ObjectNode).also { proposed ->
            (proposed.at("/Resources/ApiGatewayMethodAny/Properties/Integration") as ObjectNode).put("TimeoutInMillis", 29000)
        }.let(ObjectMapper()::writeValueAsString)
        val aws = RecordingAws(
            lambdaReferenceChange("AWS::ApiGateway::Method", "ApiGatewayMethodAny", "Integration", "ApiLambdaFunction", "False", "Never"),
            currentTemplate = currentTemplate,
        )
    }) exercise {
        assertFailsWith<IllegalStateException> { updateCloudFormation(stack, archive, template, emptyMap(), aws = aws::invoke) }
    } verify { failure ->
        verifyRejected(failure, aws, "Modify AWS::ApiGateway::Method ApiGatewayMethodAny")
    }

    @Test
    fun `executes reviewed code and runtime updates on the existing stack`() = setup(object {
        val aws = RecordingAws(
            """{"Action":"Modify","ResourceType":"AWS::Lambda::Function","LogicalResourceId":"ApiLambdaFunction",
               "Replacement":"False","Scope":["Properties"],"Details":[{"Target":{"Name":"Code"}},{"Target":{"Name":"Runtime"}}]}""",
        )
        val secret = "synthetic-secret"
    }) exercise {
        updateCloudFormation(stack, archive, functionTemplate, mapOf("SECRET_SIGNING_SECRET" to secret), aws = aws::invoke)
    } verify { updated ->
        assertTrue(updated)
        assertEquals(
            listOf(
                "describe-stack-resource",
                "get-template",
                "head-object",
                "head-object",
                "cp",
                "create-change-set",
                "change-set-create-complete",
                "describe-change-set",
                "execute-change-set",
                "stack-update-complete",
            ),
            aws.calls.map { it.operation },
        )
        val upload = aws.calls.single { it.operation == "cp" }
        val destination = upload.arguments.last()
        assertTrue(destination.startsWith("s3://current-bucket/cloudformation/$stack/"))
        val creation = aws.calls.single { it.operation == "create-change-set" }
        assertEquals(listOf("cloudformation", "create-change-set"), creation.arguments)
        val request = ObjectMapper().readTree(creation.body)
        assertEquals("UPDATE", request["ChangeSetType"].asText())
        assertEquals(stack, request["StackName"].asText())
        assertEquals(functionTemplate, request["TemplateBody"].asText())
        val parameters = request["Parameters"].associate { it["ParameterKey"].asText() to it["ParameterValue"].asText() }
        assertEquals(secret, parameters["EnvironmentSECRETSIGNINGSECRET"])
        assertEquals(destination.removePrefix("s3://current-bucket/"), parameters["LambdaArtifactKey"])
        aws.calls.filter { it.operation in setOf("describe-change-set", "execute-change-set") }.forEach { call ->
            assertEquals("reviewed-change-set", call.arguments.last())
        }
    }

    @Test
    fun `executes an in-place update that disables the default REST endpoint`() = setup(object {
        val restApi = """{"Type":"AWS::ApiGateway::RestApi","Properties":{"Name":"preview-coupling-server"}}"""
        val current = """{"Resources":{"ApiGatewayRestApi":$restApi,"ApiLambdaFunction":{"Type":"AWS::Lambda::Function"}}}"""
        val proposed = current.replace(""""Properties":{""", """"Properties":{"DisableExecuteApiEndpoint":true,""")
        val aws = RecordingAws(
            """{"Action":"Modify","ResourceType":"AWS::ApiGateway::RestApi","LogicalResourceId":"ApiGatewayRestApi",
               "Replacement":"False","Scope":["Properties"],"Details":[{"Target":{"Attribute":"Properties","Name":"DisableExecuteApiEndpoint"}}]}""",
            currentTemplate = current,
        )
    }) exercise {
        updateCloudFormation(stack, archive, proposed, emptyMap(), aws = aws::invoke)
    } verify { updated ->
        assertTrue(updated)
        assertTrue(aws.calls.any { it.operation == "execute-change-set" })
    }

    @Test
    fun `blocks an update that removes the existing REST API`() = setup(object {
        val aws = RecordingAws("""{"Action":"Remove","ResourceType":"AWS::ApiGateway::RestApi","LogicalResourceId":"ApiGatewayRestApi"}""")
    }) exercise {
        assertFailsWith<IllegalStateException> {
            updateCloudFormation(stack, archive, template, emptyMap(), aws = aws::invoke)
        }
    } verify { failure -> verifyRejected(failure, aws, "Remove AWS::ApiGateway::RestApi ApiGatewayRestApi") }

    @Test
    fun `blocks an update that could replace a Lambda function`() = setup(object {
        val aws = RecordingAws("""{"Action":"Modify","ResourceType":"AWS::Lambda::Function","LogicalResourceId":"ApiLambdaFunction","Replacement":"Conditional"}""")
    }) exercise {
        assertFailsWith<IllegalStateException> {
            updateCloudFormation(stack, archive, template, emptyMap(), aws = aws::invoke)
        }
    } verify { failure -> verifyRejected(failure, aws, "Modify AWS::Lambda::Function ApiLambdaFunction") }

    @Test
    fun `blocks an update that changes a Lambda execution role`() = setup(object {
        val aws = RecordingAws(
            """{"Action":"Modify","ResourceType":"AWS::Lambda::Function","LogicalResourceId":"ApiLambdaFunction",
               "Replacement":"False","Scope":["Properties"],"Details":[{"Target":{"Name":"Role"}}]}""",
        )
    }) exercise {
        assertFailsWith<IllegalStateException> {
            updateCloudFormation(stack, archive, template, emptyMap(), aws = aws::invoke)
        }
    } verify { failure -> verifyRejected(failure, aws, "Modify AWS::Lambda::Function ApiLambdaFunction") }

    @Test
    fun `verifies the Framework rollback artifacts before the first update and keeps versions`() = setup(object {
        val aws = RecordingAws(releaseChange)
        val environment = mapOf("SECRET_SIGNING_SECRET" to "synthetic-secret")
    }) exercise {
        updateCloudFormation(stack, archive, functionTemplate, environment, aws = aws::invoke)
    } verify { updated ->
        assertTrue(updated)
        val commandsBeforeUpload = aws.calls.takeWhile { it.operation != "cp" }
        val checkedKeys = commandsBeforeUpload.filter { it.operation == "head-object" }.map { it.arguments.last() }
        assertEquals(
            listOf("serverless/service/stage/previous/app.zip", "serverless/service/stage/previous/compiled-cloudformation-template.json"),
            checkedKeys,
        )
        assertFalse(aws.calls.any { it.operation == "delete-function" })
    }

    @Test
    fun `prunes only qualified unprotected versions after the stack updates`() = setup(object {
        val aws = RecordingAws(releaseChange)
        val environment = mapOf("SECRET_SIGNING_SECRET" to "synthetic-secret")
    }) exercise {
        updateCloudFormation(stack, archive, functionTemplate, environment, pruneVersions = true, aws = aws::invoke)
    } verify { updated ->
        assertTrue(updated)
        val deletes = aws.calls.filter { it.operation == "delete-function" }
        assertEquals(listOf(listOf("lambda", "delete-function", "--function-name", "coupling-server-preview-api", "--qualifier", "2")), deletes.map { it.arguments })
        assertTrue(aws.calls.indexOfFirst { it.operation == "stack-update-complete" } < aws.calls.indexOf(deletes.single()))
    }

    private val functionTemplate = """
        {"Resources":{"ApiLambdaFunction":{"Type":"AWS::Lambda::Function",
        "Properties":{"FunctionName":"coupling-server-preview-api"}}}}
    """.trimIndent()
    private val releaseChange = """
        {"Action":"Modify","ResourceType":"AWS::Lambda::Function","LogicalResourceId":"ApiLambdaFunction",
         "Replacement":"False","Scope":["Properties"],"Details":[{"Target":{"Name":"Code"}}]}
    """.trimIndent()

    private fun lambdaReferenceTemplate(): String {
        val json = ObjectMapper()
        val template = json.createObjectNode()
        val resources = template.putObject("Resources")
        val functionNames = mapOf(
            "ApiLambdaFunction" to "coupling-server-preview-api",
            "ConnectHandlerLambdaFunction" to "coupling-server-preview-connectHandler",
            "DisconnectHandlerLambdaFunction" to "coupling-server-preview-disconnectHandler",
            "MessageHandlerLambdaFunction" to "coupling-server-preview-messageHandler",
            "NotifyConnectLambdaFunction" to "coupling-server-preview-notifyConnect",
        )
        functionNames.forEach { (id, name) ->
            resources.putObject(id).put("Type", "AWS::Lambda::Function").putObject("Properties").put("FunctionName", name)
        }
        fun arn(function: String) = json.createObjectNode().putArray("Fn::GetAtt").add(function).add("Arn")

        listOf("ApiGatewayMethodAny", "ApiGatewayMethodProxyVarAny").forEach { id ->
            resources.putObject(id).put("Type", "AWS::ApiGateway::Method").putObject("Properties")
                .putObject("Integration").set<com.fasterxml.jackson.databind.JsonNode>("Uri", arn("ApiLambdaFunction"))
        }
        val permissions = mapOf(
            "ApiLambdaPermissionApiGateway" to "ApiLambdaFunction",
            "ConnectHandlerLambdaPermissionWebsockets" to "ConnectHandlerLambdaFunction",
            "DisconnectHandlerLambdaPermissionWebsockets" to "DisconnectHandlerLambdaFunction",
            "MessageHandlerLambdaPermissionWebsockets" to "MessageHandlerLambdaFunction",
        )
        permissions.forEach { (id, function) ->
            resources.putObject(id).put("Type", "AWS::Lambda::Permission").putObject("Properties")
                .set<com.fasterxml.jackson.databind.JsonNode>("FunctionName", arn(function))
        }
        val integrations = mapOf(
            "ConnectHandlerWebsocketsIntegration" to "ConnectHandlerLambdaFunction",
            "DisconnectHandlerWebsocketsIntegration" to "DisconnectHandlerLambdaFunction",
            "MessageHandlerWebsocketsIntegration" to "MessageHandlerLambdaFunction",
        )
        integrations.forEach { (id, function) ->
            resources.putObject(id).put("Type", "AWS::ApiGatewayV2::Integration").putObject("Properties")
                .set<com.fasterxml.jackson.databind.JsonNode>("IntegrationUri", arn(function))
        }
        resources.putObject("NotifyConnectInvocationPolicy").put("Type", "AWS::IAM::Policy").putObject("Properties")
            .putObject("PolicyDocument").putArray("Statement").addObject()
            .set<com.fasterxml.jackson.databind.JsonNode>("Resource", arn("NotifyConnectLambdaFunction"))
        return json.writeValueAsString(template)
    }

    private fun restEndpointDependencyTemplate(disabled: Boolean): String {
        val json = ObjectMapper()
        val template = json.createObjectNode()
        val resources = template.putObject("Resources")
        resources.putObject("ApiLambdaFunction").put("Type", "AWS::Lambda::Function").putObject("Properties")
            .put("FunctionName", "coupling-server-preview-api")
        resources.putObject("ApiGatewayRestApi").put("Type", "AWS::ApiGateway::RestApi").putObject("Properties")
            .put("DisableExecuteApiEndpoint", disabled)
        resources.putObject("ApiGatewayResourceProxyVar").put("Type", "AWS::ApiGateway::Resource").putObject("Properties")
            .put("ParentId", "${'$'}{ApiGatewayRestApi.RootResourceId}").put("PathPart", "{proxy+}").put("RestApiId", "${'$'}{ApiGatewayRestApi}")
        resources.putObject("ApiGatewayMethodAny").put("Type", "AWS::ApiGateway::Method").putObject("Properties")
            .put("ResourceId", "${'$'}{ApiGatewayRestApi.RootResourceId}").put("HttpMethod", "ANY")
        resources.putObject("ApiGatewayMethodProxyVarAny").put("Type", "AWS::ApiGateway::Method").putObject("Properties")
            .put("ResourceId", "${'$'}{ApiGatewayResourceProxyVar}").put("HttpMethod", "ANY")
        return json.writeValueAsString(template)
    }

    private fun restEndpointChange(
        type: String,
        id: String,
        property: String,
        source: String,
        cause: String,
        recreation: String,
        replacement: String,
    ): String {
        val dependencyDetail = """{"Target":{"Attribute":"Properties","Name":"$property","RequiresRecreation":"$recreation"},
            "Evaluation":"Dynamic","ChangeSource":"$source","CausingEntity":"$cause"}"""
        val lambdaIntegrationDetail = if (type == "AWS::ApiGateway::Method") """,{"Target":{"Attribute":"Properties","Name":"Integration","RequiresRecreation":"Never"},
            "Evaluation":"Dynamic","ChangeSource":"ResourceAttribute","CausingEntity":"ApiLambdaFunction.Arn"}""" else ""
        return """{"Action":"Modify","ResourceType":"$type","LogicalResourceId":"$id","Replacement":"$replacement",
            "Scope":["Properties"],"Details":[$dependencyDetail$lambdaIntegrationDetail]}"""
    }

    private fun lambdaReferenceChange(
        type: String,
        id: String,
        property: String,
        function: String,
        replacement: String,
        recreation: String,
    ) = """{"Action":"Modify","ResourceType":"$type","LogicalResourceId":"$id","Replacement":"$replacement",
       "Scope":["Properties"],"Details":[{"Target":{"Attribute":"Properties","Name":"$property","RequiresRecreation":"$recreation"},
       "Evaluation":"Dynamic","ChangeSource":"ResourceAttribute","CausingEntity":"$function.Arn"}]}"""

    private fun verifyRejected(failure: IllegalStateException, aws: RecordingAws, finding: String) {
        assertEquals("Unexpected CloudFormation change: $finding.", failure.message)
        assertEquals("delete-change-set", aws.calls.last().operation)
        assertFalse(aws.calls.any { it.operation == "execute-change-set" })
    }

    private class RecordingAws(
        private val changes: List<String>,
        private val currentTemplate: String = """
            {"Resources":{"ApiLambdaFunction":{"Type":"AWS::Lambda::Function","Properties":{"FunctionName":"coupling-server-preview-api",
            "Code":{"S3Key":"serverless/service/stage/previous/app.zip"}}}}}
        """.trimIndent(),
    ) {
        constructor(change: String, currentTemplate: String = defaultCurrentTemplate) : this(listOf(change), currentTemplate)

        val calls = mutableListOf<Call>()

        fun invoke(arguments: List<String>, body: String?): AwsDeploymentResult {
            val call = Call(arguments, body)
            calls += call
            return when (call.operation) {
                "describe-stack-resource" -> AwsDeploymentResult(0, """{"StackResourceDetail":{"PhysicalResourceId":"current-bucket"}}""")

                "get-template" -> AwsDeploymentResult(
                    0,
                    """{"TemplateBody":$currentTemplate}""",
                )

                "list-stack-resources" -> AwsDeploymentResult(
                    0,
                    """{"StackResourceSummaries":[{"ResourceType":"AWS::Lambda::Version",
                      "PhysicalResourceId":"arn:aws:lambda:us-east-1:123:function:coupling-server-preview-api:4"}]}""",
                )

                "list-versions-by-function" -> AwsDeploymentResult(
                    0,
                    (1..15).joinToString(",", prefix = "{\"Versions\":[", postfix = "]}") { """{"Version":"$it"}""" },
                )

                "list-aliases" -> AwsDeploymentResult(
                    0,
                    """{"Aliases":[{"FunctionVersion":"1","RoutingConfig":{"AdditionalVersionWeights":{"3":0.1}}}]}""",
                )

                "create-change-set" -> AwsDeploymentResult(0, """{"Id":"reviewed-change-set"}""")

                "describe-change-set" -> AwsDeploymentResult(
                    0,
                    """{"Status":"CREATE_COMPLETE","ExecutionStatus":"AVAILABLE","Changes":[${changes.joinToString(",") { """{"Type":"Resource","ResourceChange":$it}""" }}]}""",
                )

                "cp", "head-object", "change-set-create-complete", "execute-change-set", "stack-update-complete", "delete-function" -> AwsDeploymentResult(0, "")

                else -> error("Unexpected operation: ${call.operation}")
            }
        }

        companion object {
            private val defaultCurrentTemplate = """
                {"Resources":{"ApiLambdaFunction":{"Type":"AWS::Lambda::Function","Properties":{"FunctionName":"coupling-server-preview-api",
                "Code":{"S3Key":"serverless/service/stage/previous/app.zip"}}}}}
            """.trimIndent()
        }
    }

    private data class Call(val arguments: List<String>, val body: String?) {
        val operation: String
            get() = if (arguments[1] == "wait") arguments[2] else arguments[1]
    }
}
