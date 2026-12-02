package com.zegreatrob.coupling.plugins.deploy

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CloudFormationTemplateTest {
    private val json = ObjectMapper()
    private val deployment = File("../server/deploy")
    private val archive = "abc".toByteArray()

    @Test
    fun `preserves the socket deployment identity for each existing stack`() {
        val expectedDeployments = mapOf(
            "prod" to "WebsocketsDeploymentkb3wsTJNqRBS7VomzuSV6xaLoQsUeF1GpNiZzemZQs",
            "sandbox" to "WebsocketsDeploymentpahvOFukiCtOYbQuH3Y3LRR0MbBSavynq9wtNMFeog",
            "prerelease" to "WebsocketsDeploymentqpdUYBkc0A0ncUgZ87JcONMEWRYh2FaXz7e8C4ocV8",
        )

        val stacks = expectedDeployments.keys.associateWith { stage -> json.readTree(render(stage)) }

        stacks.forEach { (stage, template) ->
            val resources = template["Resources"]
            val deploymentId = resources.at("/WebsocketsDeploymentStage/Properties/DeploymentId/Ref").asText()
            assertEquals(expectedDeployments.getValue(stage), deploymentId)
            assertEquals("AWS::ApiGatewayV2::Deployment", resources[deploymentId]["Type"].asText())
            assertEquals(stage, resources.at("/WebsocketsDeploymentStage/Properties/StageName").asText())
            assertEquals(
                "coupling-server-$stage-notifyConnect",
                resources.at("/NotifyConnectLambdaFunction/Properties/FunctionName").asText(),
            )
        }
    }

    @Test
    fun `renders a new stack from copied stage configuration`() {
        val configuration = json.readTree(File(deployment, "config.sandbox.json")) as ObjectNode
        configuration.put("WEBSOCKET_DEPLOYMENT_LOGICAL_ID", "PreviewSocketDeployment")
        configuration.put("DYNAMO_PREFIX", "preview-")

        val template = json.readTree(render("preview", configuration = configuration.toString()))

        val resources = template["Resources"]
        assertEquals(
            "PreviewSocketDeployment",
            resources.at("/WebsocketsDeploymentStage/Properties/DeploymentId/Ref").asText(),
        )
        assertEquals("AWS::ApiGatewayV2::Deployment", resources["PreviewSocketDeployment"]["Type"].asText())
        assertEquals("coupling-server-preview-api", resources.at("/ApiLambdaFunction/Properties/FunctionName").asText())
        assertTrue(resources["IamRoleLambdaExecution"].toString().contains("table/preview-TRIBE"))
    }

    @Test
    fun `rendering the same release reproduces the template`() {
        val first = render("prod")

        val retry = render("prod")

        assertEquals(first, retry)
    }

    @Test
    fun `a new release rotates only the Lambda versions and REST deployment`() {
        val previousResources = json.readTree(render("prod"))["Resources"]
        val expectedTypes = mapOf("AWS::Lambda::Version" to 5, "AWS::ApiGateway::Deployment" to 1)

        val next = json.readTree(render("prod", version = "1.2.4"))

        val nextResources = next["Resources"]
        val removed = previousResources.properties().filter { (id, _) -> !nextResources.has(id) }
        val added = nextResources.properties().filter { (id, _) -> !previousResources.has(id) }
        assertEquals(expectedTypes, removed.groupingBy { it.value["Type"].asText() }.eachCount())
        assertEquals(expectedTypes, added.groupingBy { it.value["Type"].asText() }.eachCount())
        previousResources.properties().filter { (id, _) -> nextResources.has(id) }.forEach { (id, resource) ->
            assertEquals(resource, nextResources[id], id)
        }
        val versions = added.filter { it.value["Type"].asText() == "AWS::Lambda::Version" }
        versions.forEach { (id, version) ->
            assertEquals("Retain", version["DeletionPolicy"].asText())
            assertEquals("ungWv48Bz+pBQUDeXa4iI7ADYaOWF3qctBD/YfIAFa0=", version["Properties"]["CodeSha256"].asText())
            val functionId = version.at("/Properties/FunctionName/Ref").asText()
            assertEquals(id, next.at("/Outputs/${functionId}QualifiedArn/Value/Ref").asText())
        }
    }

    @Test
    fun `published version hashes follow the input archive bytes`() {
        val replacementArchive = "hello".toByteArray()

        val template = json.readTree(render("prod", bytes = replacementArchive))

        val versions = template["Resources"].filter { it["Type"].asText() == "AWS::Lambda::Version" }
        assertEquals(5, versions.size)
        versions.forEach { version ->
            assertEquals("LPJNul+wow4m6DsqxbninhsWHlwfp0JecwQzYpOLmCQ=", version.at("/Properties/CodeSha256").asText())
        }
    }

    @Test
    fun `exposes the Framework environment contract through secret-safe parameters`() {
        val service = ObjectMapper(YAMLFactory()).readTree(File("../server/serverless.yml"))
        val secret = "test-secret-that-must-stay-out-of-the-template"
        val configuration = json.readTree(File(deployment, "config.prod.json")) as ObjectNode
        configuration.put("SECRET_SIGNING_SECRET", secret)

        val output = render("prod", configuration = configuration.toString())

        assertFalse(output.contains(secret))
        val template = json.readTree(output)
        val expectedKeys = service.at("/provider/environment").properties().map { it.key }.toSet()
        val functions = template["Resources"].filter { it["Type"].asText() == "AWS::Lambda::Function" }
        assertEquals(5, functions.size)
        functions.forEach { function ->
            val variables = function.at("/Properties/Environment/Variables")
            assertEquals(expectedKeys, variables.properties().map { it.key }.toSet())
            variables.properties().forEach { (key, reference) ->
                val parameterName = "Environment${key.replace("_", "")}"
                assertEquals(parameterName, reference["Ref"].asText())
                val parameter = template["Parameters"][parameterName]
                assertEquals("String", parameter["Type"].asText())
                assertTrue(parameter["NoEcho"].asBoolean())
                assertFalse(parameter.has("Default"))
            }
        }
    }

    private fun render(
        stage: String,
        version: String = "1.2.3",
        bytes: ByteArray = archive,
        configuration: String = File(deployment, "config.$stage.json").readText(),
    ): String = renderCloudFormation(
        File(deployment, "cloudformation.json").readText(),
        bytes,
        configuration,
        File(deployment, "dynamodb-iam.json").readText(),
        stage,
        version,
    )
}
