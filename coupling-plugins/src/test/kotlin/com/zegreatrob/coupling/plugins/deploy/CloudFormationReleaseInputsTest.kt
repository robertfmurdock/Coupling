package com.zegreatrob.coupling.plugins.deploy

import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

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
        assertFailsWith<IllegalStateException> {
            optionalDeploymentParameter(AwsDeploymentResult(254, "", "AccessDeniedException"), "/example")
        }
    }
}

class CloudFormationUpdateTest {
    @Test
    fun `executes the reviewed update on the existing stack`() {
        val operations = mutableListOf<String>()

        val updated = updateCloudFormation(
            "coupling-server-preview",
            File("../server/serverless.yml"),
            """{"Resources":{}}""",
            mapOf("SECRET_SIGNING_SECRET" to "synthetic-secret"),
        ) { args, input ->
            val operation = args[1]
            operations += operation
            when (operation) {
                "describe-stack-resource" -> AwsDeploymentResult(0, """{"StackResourceDetail":{"PhysicalResourceId":"current-bucket"}}""")

                "cp" -> {
                    assertEquals(true, args.last().startsWith("s3://current-bucket/"))
                    AwsDeploymentResult(0, "")
                }

                "create-change-set" -> {
                    assertEquals(listOf("cloudformation", "create-change-set"), args)
                    val request = ObjectMapper().readTree(input)
                    assertEquals("UPDATE", request["ChangeSetType"].asText())
                    assertEquals("coupling-server-preview", request["StackName"].asText())
                    val secret = request["Parameters"].single { it["ParameterKey"].asText() == "EnvironmentSECRETSIGNINGSECRET" }
                    assertEquals("synthetic-secret", secret["ParameterValue"].asText())
                    AwsDeploymentResult(0, """{"Id":"reviewed-change-set"}""")
                }

                "describe-change-set" -> AwsDeploymentResult(
                    0,
                    """{"Status":"CREATE_COMPLETE","ExecutionStatus":"AVAILABLE","Changes":[
                      {"Type":"Resource","ResourceChange":{"Action":"Modify","ResourceType":"AWS::Lambda::Function",
                       "LogicalResourceId":"ApiLambdaFunction","Replacement":"False"}}]}""",
                )

                "execute-change-set" -> {
                    assertEquals("reviewed-change-set", args.last())
                    AwsDeploymentResult(0, "")
                }

                "wait" -> AwsDeploymentResult(0, "")

                else -> error("Unexpected operation")
            }
        }

        assertEquals(true, updated)
        assertEquals(
            listOf("describe-stack-resource", "cp", "create-change-set", "wait", "describe-change-set", "execute-change-set", "wait"),
            operations,
        )
    }

    @Test
    fun `rejects deletion replacement or role changes to stable resources`() {
        for (change in listOf(
            """{"Action":"Remove","ResourceType":"AWS::ApiGateway::RestApi","LogicalResourceId":"ApiGatewayRestApi"}""",
            """{"Action":"Modify","ResourceType":"AWS::Lambda::Function","LogicalResourceId":"ApiLambdaFunction","Replacement":"Conditional"}""",
            """{"Action":"Modify","ResourceType":"AWS::Lambda::Function","LogicalResourceId":"ApiLambdaFunction",
               "Replacement":"False","Scope":["Properties"],"Details":[{"Target":{"Name":"Role"}}]}""",
        )) {
            assertFailsWith<IllegalStateException> {
                verifyCloudFormationChanges("""{"Changes":[{"Type":"Resource","ResourceChange":$change}]}""")
            }
        }
    }
}
