package com.zegreatrob.coupling.plugins.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AwsSsmHelpersTest {
    @Test
    fun `reads an individual secret by parameter name`() {
        assertEquals(
            "test-password",
            awsSsmParameterFrom(
                """{"Parameters":[{"Name":"/other","Value":"other"},{"Name":"/local/test-password","Value":"test-password"}]}""",
                "/local/test-password",
            ),
        )
    }

    @Test
    fun `rejects a missing secret without exposing other values`() {
        val failure = assertFailsWith<IllegalStateException> {
            awsSsmParameterFrom(
                """{"Parameters":[{"Name":"/other","Value":"private-value"}],"InvalidParameters":["/local/test-password"]}""",
                "/local/test-password",
            )
        }
        assertEquals("AWS SSM parameter is unavailable: /local/test-password.", failure.message)
    }

    @Test
    fun `rejects a blank secret`() {
        val failure = assertFailsWith<IllegalStateException> {
            awsSsmParameterFrom(
                """{"Parameters":[{"Name":"/local/test-password","Value":" "}]}""",
                "/local/test-password",
            )
        }
        assertEquals("AWS SSM parameter is unavailable: /local/test-password.", failure.message)
    }
}
