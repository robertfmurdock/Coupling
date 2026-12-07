package com.zegreatrob.coupling.cli

import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.setup
import kotlin.test.Test

class SupportedRuntimeTest {

    @Test
    fun runtimeWithoutHybridTlsIsRejectedWithItsVersion() = setup(object {
        val javaVersion = "25+36-LTS"
        val tlsNamedGroups = listOf("x25519", "secp256r1")
    }) exercise {
        unsupportedRuntimeMessage(javaVersion, tlsNamedGroups)
    } verify { message ->
        message.assertIsEqualTo(
            "The Coupling JVM CLI requires a Java runtime whose TLS offers post-quantum X25519MLKEM768, " +
                "but Java 25+36-LTS does not. Use a current Java 25 LTS update or newer, " +
                "or use the npm CLI (@continuous-excellence/coupling-cli).",
        )
    }

    @Test
    fun runtimeOfferingHybridTlsIsAccepted() = setup(object {
        val javaVersion = "25.0.5.1+2-LTS"
        val tlsNamedGroups = listOf("X25519MLKEM768", "x25519", "secp256r1")
    }) exercise {
        unsupportedRuntimeMessage(javaVersion, tlsNamedGroups)
    } verify { message ->
        message.assertIsEqualTo(null)
    }
}
