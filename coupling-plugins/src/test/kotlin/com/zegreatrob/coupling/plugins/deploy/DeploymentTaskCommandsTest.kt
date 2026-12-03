package com.zegreatrob.coupling.plugins.deploy

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DeploymentTaskCommandsTest {
    @Test
    fun `configures the Serverless REST endpoint to use the custom domain`() {
        val service = ObjectMapper(YAMLFactory()).readTree(
            serverlessConfigContents(
                File("../server/serverless.yml").readText(),
                File("../libraries/js-dependencies/package.json").readText(),
                "24",
            ),
        )
        assertEquals(true, service.at("/provider/apiGateway/disableDefaultEndpoint").booleanValue())
        assertEquals("${'$'}{self:provider.environment.PUBLIC_URL}", service.at("/resources/Outputs/ServiceEndpoint/Value").asText())
    }

    @Test
    fun `renders the Serverless framework and runtime versions`() {
        assertEquals(
            """
            service: coupling-server
            frameworkVersion: '4.12.3'
            provider:
              runtime: nodejs24.x
            """.trimIndent(),
            serverlessConfigContents(
                """
                service: coupling-server
                frameworkVersion: '4'
                provider:
                  runtime: nodejs@SERVER_NODE_MAJOR@.x
                """.trimIndent(),
                """{"devDependencies":{"serverless":"4.12.3"}}""",
                "24",
            ),
        )
    }

    @Test
    fun `rejects a package manifest without a Serverless version`() {
        val failure = assertFailsWith<IllegalArgumentException> {
            serverlessConfigContents("frameworkVersion: '4'", "{}", "24")
        }

        assertEquals("Unable to find the Serverless version in package manifest", failure.message)
    }

    @Test
    fun `rejects a Serverless template without a framework version declaration`() {
        val failure = assertFailsWith<IllegalArgumentException> {
            serverlessConfigContents("service: coupling-server", """{"serverless":"4.12.3"}""", "24")
        }

        assertEquals("Unable to find the frameworkVersion declaration in Serverless template", failure.message)
    }

    @Test
    fun `builds an S3 sync command`() {
        assertEquals(
            listOf(
                "aws",
                "s3",
                "sync",
                "/tmp/coupling-cli",
                "s3://assets.zegreatrob.com/coupling-cli/1.2.3",
            ),
            s3SyncCommand(File("/tmp/coupling-cli"), "s3://assets.zegreatrob.com/coupling-cli/1.2.3"),
        )
    }

    @Test
    fun `builds the client S3 sync command`() {
        assertEquals(
            listOf(
                "aws",
                "s3",
                "sync",
                "/tmp/coupling-client",
                "s3://assets.zegreatrob.com/coupling/1.2.3",
            ),
            s3SyncCommand(File("/tmp/coupling-client"), "s3://assets.zegreatrob.com/coupling/1.2.3"),
        )
    }
}
