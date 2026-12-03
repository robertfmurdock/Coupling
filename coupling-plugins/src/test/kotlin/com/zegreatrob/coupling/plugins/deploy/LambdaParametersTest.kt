package com.zegreatrob.coupling.plugins.deploy

import com.zegreatrob.testmints.setup
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LambdaParametersTest {
    private val sources = File("../server/deploy/lambda-environment.json").readText()
    private val stage = """
        {"APP_TITLE":"Preview","CLIENT_BASENAME":"","PUBLIC_URL":"https://preview.example",
         "DYNAMO_PREFIX":"preview-","DYNAMODB_SCHEMA_MIGRATION_MODE":"disabled",
         "WEBSOCKET_HOST":"socket.example","SECRET_SIGNING_SECRET":"stage-secret"}
    """.trimIndent()

    @Test
    fun `resolves configuration in Framework order and preserves empty strings`() = setup(object {
        val lookups = mutableListOf<String>()
        val environment = mapOf(
            "WEBSOCKET_HOST" to "override.example",
            "PUBLIC_URL" to "https://ignored.example",
            "SECRET_SIGNING_SECRET" to "ignored",
            "SLACK_CLIENT_ID" to "environment",
            "CLIENT_URL" to "https://assets.example/1.2.3",
        )

        val storedParameters = mapOf(
            "/preview/slack_client_secret" to "stored-slack-secret",
            "/preview/slack_signing_secret" to "stored-slack-signing-secret",
            "/preview/discord_client_id" to "stored-discord-id",
            "/preview/discord_client_secret" to "stored-discord-secret",
            "/preview/stripe_pk" to "stored-stripe-publishable",
            "/preview/stripe_sk" to "stored-stripe-secret",
            "/AZURE_AD_CLIENT_ID" to "stored-azure-id",
        )
    }) exercise {
        lambdaParameters(sources, stage, "preview", environment::get) { name ->
            lookups += name
            storedParameters[name]
        }
    } verify { parameters ->
        assertEquals("override.example", parameters["WEBSOCKET_HOST"])
        assertEquals("https://preview.example", parameters["PUBLIC_URL"])
        assertEquals("stage-secret", parameters["SECRET_SIGNING_SECRET"])
        assertEquals("environment", parameters["SLACK_CLIENT_ID"])
        assertEquals(storedParameters.getValue("/preview/slack_client_secret"), parameters["SLACK_CLIENT_SECRET"])
        assertEquals(storedParameters.getValue("/AZURE_AD_CLIENT_ID"), parameters["AZURE_AD_CLIENT_ID"])
        assertEquals("", parameters["CLIENT_BASENAME"])
        assertEquals("", parameters["AUTH0_CLIENT_ID"])
        assertEquals("live", parameters["DISCORD_MODE"])
        assertEquals("https://assets.example/1.2.3", parameters["CLIENT_URL"])
        assertEquals("preview", parameters["STAGE"])
        assertEquals(storedParameters.keys + setOf("/AUTH0_CLIENT_ID", "/AZURE_AD_CLIENT_SECRET"), lookups.toSet())
    }

    @Test
    fun `requires the stage title even when external sources are available`() = setup(object {
        val emptyStage = "{}"
    }) exercise {
        assertFailsWith<IllegalStateException> {
            lambdaParameters(sources, emptyStage, "preview", { "environment" }, { "ssm" })
        }
    } verify { failure -> assertEquals("No value configured for APP_TITLE", failure.message) }

    @Test
    fun `fails with the missing key when a required parameter has no value`() = setup(object {
        val requiredStage = stage
    }) exercise {
        assertFailsWith<IllegalStateException> {
            lambdaParameters(sources, requiredStage, "preview", { null }, { null })
        }
    } verify { failure -> assertEquals("No value configured for SLACK_CLIENT_ID", failure.message) }

    @Test
    fun `propagates an SSM access failure instead of applying the optional fallback`() = setup(object {
        val denied = IllegalStateException("access denied")
    }) exercise {
        assertFailsWith<IllegalStateException> {
            lambdaParameters(sources, stage, "preview", { null }) { name ->
                if (name == "/AUTH0_CLIENT_ID") throw denied
                "ssm"
            }
        }
    } verify { failure -> assertEquals(denied, failure) }
}
