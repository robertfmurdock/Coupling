package com.zegreatrob.coupling.plugins.deploy

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import com.zegreatrob.testmints.setup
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
    fun `exposes the REST custom domain and disables the default endpoint`() = setup(object {
        val stage = "sandbox"
    }) exercise {
        json.readTree(render(stage))
    } verify { template ->
        assertEquals(true, template.at("/Resources/ApiGatewayRestApi/Properties/DisableExecuteApiEndpoint").booleanValue())
        assertEquals("EnvironmentPUBLICURL", template.at("/Outputs/ServiceEndpoint/Value/Ref").asText())
        assertFalse(template.at("/Resources/WebsocketsApi/Properties").has("DisableExecuteApiEndpoint"))
    }

    @Test
    fun `all Lambda functions use the selected server Node major`() = setup(object {
        val major = "26"
    }) exercise {
        json.readTree(render("prod", major = major))["Resources"].filter { it["Type"].asText() == "AWS::Lambda::Function" }
    } verify { functions ->
        assertEquals(5, functions.size)
        functions.forEach { assertEquals("nodejs$major.x", it.at("/Properties/Runtime").asText()) }
    }

    @Test
    fun `preserves the socket deployment identity for each existing stack`() = setup(object {
        val expectedDeployments = mapOf(
            "prod" to "WebsocketsDeploymentkb3wsTJNqRBS7VomzuSV6xaLoQsUeF1GpNiZzemZQs",
            "sandbox" to "WebsocketsDeploymentpahvOFukiCtOYbQuH3Y3LRR0MbBSavynq9wtNMFeog",
            "prerelease" to "WebsocketsDeploymentqpdUYBkc0A0ncUgZ87JcONMEWRYh2FaXz7e8C4ocV8",
        )
    }) exercise {
        expectedDeployments.keys.associateWith { stage -> json.readTree(render(stage)) }
    } verify { stacks ->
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
    fun `renders a new stack from copied stage configuration`() = setup(object {
        val configuration = (json.readTree(File(deployment, "config.sandbox.json")) as ObjectNode).apply {
            put("WEBSOCKET_DEPLOYMENT_LOGICAL_ID", "PreviewSocketDeployment")
            put("DYNAMO_PREFIX", "preview-")
        }
    }) exercise {
        json.readTree(render("preview", configuration = configuration.toString()))
    } verify { template ->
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
    fun `rendering the same release reproduces the template`() = setup(object {
        val first = render("prod")
    }) exercise {
        render("prod")
    } verify { retry -> assertEquals(first, retry) }

    @Test
    fun `a new release rotates only the Lambda versions and REST deployment`() = setup(object {
        val previousResources = json.readTree(render("prod"))["Resources"]
        val expectedTypes = mapOf("AWS::Lambda::Version" to 5, "AWS::ApiGateway::Deployment" to 1)
    }) exercise {
        json.readTree(render("prod", version = "1.2.4"))
    } verify { next ->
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
    fun `published version hashes follow the input archive bytes`() = setup(object {
        val replacementArchive = "hello".toByteArray()
    }) exercise {
        json.readTree(render("prod", bytes = replacementArchive))
    } verify { template ->
        val versions = template["Resources"].filter { it["Type"].asText() == "AWS::Lambda::Version" }
        assertEquals(5, versions.size)
        versions.forEach { version ->
            assertEquals("LPJNul+wow4m6DsqxbninhsWHlwfp0JecwQzYpOLmCQ=", version.at("/Properties/CodeSha256").asText())
        }
    }

    @Test
    fun `exposes the Framework environment contract through secret-safe parameters`() = setup(object {
        val service = ObjectMapper(YAMLFactory()).readTree(File("../server/serverless.yml"))
        val secret = "test-secret-that-must-stay-out-of-the-template"
        val configuration = (json.readTree(File(deployment, "config.prod.json")) as ObjectNode).apply {
            put("SECRET_SIGNING_SECRET", secret)
        }
    }) exercise {
        render("prod", configuration = configuration.toString())
    } verify { output ->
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
        major: String = "24",
        configuration: String = File(deployment, "config.$stage.json").readText(),
    ): String = renderCloudFormation(
        File(deployment, "cloudformation.json").readText(),
        bytes,
        configuration,
        File(deployment, "dynamodb-iam.json").readText(),
        stage,
        version,
        major,
    )
}
