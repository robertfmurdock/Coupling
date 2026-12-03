package com.zegreatrob.coupling.plugins.deploy

import com.fasterxml.jackson.databind.ObjectMapper
import com.zegreatrob.testmints.setup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class CloudFormationReleasePolicyTest {
    @Test
    fun `changes only Lambda version identities when a resolved value changes`() = setup(object {
        val template = """
            {"Resources":{"ApiLambdaFunction":{"Type":"AWS::Lambda::Function"},
            "ApiLambdaVersionAbc":{"Type":"AWS::Lambda::Version"}},
             "Outputs":{"Version":{"Value":{"Ref":"ApiLambdaVersionAbc"}}}}
        """.trimIndent()
        val inputs = mapOf("SECRET_SIGNING_SECRET" to "synthetic-signing-key", "CLIENT_URL" to "original")
        val json = ObjectMapper()
        val original = json.readTree(withLambdaConfigurationIdentity(template, inputs))
    }) exercise {
        json.readTree(withLambdaConfigurationIdentity(template, inputs + ("CLIENT_URL" to "changed")))
    } verify { updated ->
        val oldId = original.at("/Outputs/Version/Value/Ref").asText()
        val newId = updated.at("/Outputs/Version/Value/Ref").asText()
        assertNotEquals(oldId, newId)
        assertEquals("AWS::Lambda::Version", updated.at("/Resources/$newId/Type").asText())
        assertEquals(original.at("/Resources/ApiLambdaFunction"), updated.at("/Resources/ApiLambdaFunction"))
        assertEquals(original, json.readTree(withLambdaConfigurationIdentity(template, inputs.entries.reversed().associate { it.toPair() })))
    }

    @Test
    fun `prunes only published versions outside the rollback window and alias targets`() = setup(object {
        val published = listOf("\$LATEST") + (1..16).map(Int::toString)
        val aliasTargets = setOf("1", "3")
    }) exercise {
        prunableLambdaVersions(published, aliasTargets)
    } verify { prunable ->
        assertEquals(listOf("5", "4", "2"), prunable)
    }
}
