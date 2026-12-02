package com.zegreatrob.coupling.plugins.deploy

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
    fun `resolves configuration in Framework order and preserves empty strings`() {
        val lookups = mutableListOf<String>()
        val environment = mapOf(
            "WEBSOCKET_HOST" to "override.example",
            "PUBLIC_URL" to "https://ignored.example",
            "SECRET_SIGNING_SECRET" to "ignored",
            "SLACK_CLIENT_ID" to "environment",
            "CLIENT_URL" to "https://assets.example/1.2.3",
        )

        val parameters = lambdaParameters(sources, stage, "preview", environment::get) { name ->
            lookups += name
            if (name.startsWith("/preview/")) "ssm" else null
        }

        assertEquals("override.example", parameters["WEBSOCKET_HOST"])
        assertEquals("https://preview.example", parameters["PUBLIC_URL"])
        assertEquals("stage-secret", parameters["SECRET_SIGNING_SECRET"])
        assertEquals("environment", parameters["SLACK_CLIENT_ID"])
        assertEquals("ssm", parameters["SLACK_CLIENT_SECRET"])
        assertEquals("", parameters["CLIENT_BASENAME"])
        assertEquals("", parameters["AUTH0_CLIENT_ID"])
        assertEquals("live", parameters["DISCORD_MODE"])
        assertEquals("https://assets.example/1.2.3", parameters["CLIENT_URL"])
        assertEquals("preview", parameters["STAGE"])
        assertEquals(false, "/preview/secret_signing_secret" in lookups)
        assertEquals(false, "/preview/slack_client_id" in lookups)
    }

    @Test
    fun `requires the stage title even when external sources are available`() {
        val failure = assertFailsWith<IllegalStateException> {
            lambdaParameters(sources, "{}", "preview", { "environment" }, { "ssm" })
        }

        assertEquals("No value configured for APP_TITLE", failure.message)
    }

    @Test
    fun `fails with the missing key when a required parameter has no value`() {
        val failure = assertFailsWith<IllegalStateException> {
            lambdaParameters(sources, stage, "preview", { null }, { null })
        }

        assertEquals("No value configured for SLACK_CLIENT_ID", failure.message)
    }

    @Test
    fun `propagates an SSM access failure instead of applying the optional fallback`() {
        val denied = IllegalStateException("access denied")

        val failure = assertFailsWith<IllegalStateException> {
            lambdaParameters(sources, stage, "preview", { null }) { name ->
                if (name == "/AUTH0_CLIENT_ID") throw denied
                "ssm"
            }
        }

        assertEquals(denied, failure)
    }
}
