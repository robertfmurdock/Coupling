package com.zegreatrob.coupling.plugins.deploy

import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CloudFormationReleaseInputsTest {
    @Test
    fun `accepts an absent parameter reported by SSM`() {
        val value = optionalDeploymentParameter(
            AwsDeploymentResult(254, "", "An error occurred (ParameterNotFound) when calling the GetParameter operation"),
            "/optional",
        )

        assertNull(value)
    }

    @Test
    fun `preserves the returned string`() {
        val value = optionalDeploymentParameter(
            AwsDeploymentResult(0, """{"Parameter":{"Name":"/example","Value":"a,b = c"}}"""),
            "/example",
        )

        assertEquals("a,b = c", value)
    }

    @Test
    fun `rejects an access failure instead of falling back`() {
        val response = AwsDeploymentResult(254, "", "AccessDeniedException")

        val failure = assertFailsWith<IllegalStateException> {
            optionalDeploymentParameter(response, "/example")
        }

        assertEquals("Unable to read AWS SSM parameter /example.", failure.message)
    }
}

class CloudFormationUpdateTest {
    private val archive = File("../server/serverless.yml")
    private val stack = "coupling-server-preview"
    private val template = """{"Resources":{}}"""

    @Test
    fun `executes the reviewed update on the existing stack`() {
        val aws = RecordingAws(
            """{"Action":"Modify","ResourceType":"AWS::Lambda::Function","LogicalResourceId":"ApiLambdaFunction",
               "Replacement":"False","Scope":["Properties"],"Details":[{"Target":{"Name":"Code"}}]}""",
        )
        val secret = "synthetic-secret"

        val updated = updateCloudFormation(stack, archive, template, mapOf("SECRET_SIGNING_SECRET" to secret), aws = aws::invoke)

        assertTrue(updated)
        assertEquals(
            listOf(
                "describe-stack-resource",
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
        assertEquals(template, request["TemplateBody"].asText())
        val parameters = request["Parameters"].associate { it["ParameterKey"].asText() to it["ParameterValue"].asText() }
        assertEquals(secret, parameters["EnvironmentSECRETSIGNINGSECRET"])
        assertEquals(destination.removePrefix("s3://current-bucket/"), parameters["LambdaArtifactKey"])
        aws.calls.filter { it.operation in setOf("describe-change-set", "execute-change-set") }.forEach { call ->
            assertEquals("reviewed-change-set", call.arguments.last())
        }
    }

    @Test
    fun `blocks an update that removes the existing REST API`() {
        assertRejectedUpdate(
            """{"Action":"Remove","ResourceType":"AWS::ApiGateway::RestApi","LogicalResourceId":"ApiGatewayRestApi"}""",
            "Remove AWS::ApiGateway::RestApi ApiGatewayRestApi",
        )
    }

    @Test
    fun `blocks an update that could replace a Lambda function`() {
        assertRejectedUpdate(
            """{"Action":"Modify","ResourceType":"AWS::Lambda::Function","LogicalResourceId":"ApiLambdaFunction","Replacement":"Conditional"}""",
            "Modify AWS::Lambda::Function ApiLambdaFunction",
        )
    }

    @Test
    fun `blocks an update that changes a Lambda execution role`() {
        assertRejectedUpdate(
            """{"Action":"Modify","ResourceType":"AWS::Lambda::Function","LogicalResourceId":"ApiLambdaFunction",
               "Replacement":"False","Scope":["Properties"],"Details":[{"Target":{"Name":"Role"}}]}""",
            "Modify AWS::Lambda::Function ApiLambdaFunction",
        )
    }

    @Test
    fun `verifies the Framework rollback artifacts before the first update and keeps versions`() {
        val aws = RecordingAws(releaseChange)
        val environment = mapOf("SECRET_SIGNING_SECRET" to "synthetic-secret")

        val updated = updateCloudFormation(stack, archive, functionTemplate, environment, aws = aws::invoke)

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
    fun `prunes only qualified unprotected versions after the stack updates`() {
        val aws = RecordingAws(releaseChange)
        val environment = mapOf("SECRET_SIGNING_SECRET" to "synthetic-secret")

        updateCloudFormation(stack, archive, functionTemplate, environment, pruneVersions = true, aws = aws::invoke)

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

    private fun assertRejectedUpdate(change: String, finding: String) {
        val aws = RecordingAws(change)

        val failure = assertFailsWith<IllegalStateException> {
            updateCloudFormation(stack, archive, template, emptyMap(), aws = aws::invoke)
        }

        assertEquals("Unexpected CloudFormation change: $finding.", failure.message)
        assertEquals("describe-change-set", aws.calls.last().operation)
        assertFalse(aws.calls.any { it.operation == "execute-change-set" })
    }

    private class RecordingAws(private val change: String) {
        val calls = mutableListOf<Call>()

        fun invoke(arguments: List<String>, body: String?): AwsDeploymentResult {
            val call = Call(arguments, body)
            calls += call
            return when (call.operation) {
                "describe-stack-resource" -> AwsDeploymentResult(0, """{"StackResourceDetail":{"PhysicalResourceId":"current-bucket"}}""")

                "get-template" -> AwsDeploymentResult(
                    0,
                    """{"TemplateBody":{"Resources":{"ApiLambdaFunction":{"Type":"AWS::Lambda::Function",
                      "Properties":{"Code":{"S3Key":"serverless/service/stage/previous/app.zip"}}}}}}""",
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
                    """{"Status":"CREATE_COMPLETE","ExecutionStatus":"AVAILABLE","Changes":[{"Type":"Resource","ResourceChange":$change}]}""",
                )

                "cp", "head-object", "change-set-create-complete", "execute-change-set", "stack-update-complete", "delete-function" -> AwsDeploymentResult(0, "")

                else -> error("Unexpected operation: ${call.operation}")
            }
        }
    }

    private data class Call(val arguments: List<String>, val body: String?) {
        val operation: String
            get() = if (arguments[1] == "wait") arguments[2] else arguments[1]
    }
}
