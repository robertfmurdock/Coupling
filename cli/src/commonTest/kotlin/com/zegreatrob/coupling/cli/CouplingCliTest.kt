package com.zegreatrob.coupling.cli

import com.github.ajalt.clikt.command.test
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.ScopeMint
import com.zegreatrob.testmints.async.asyncSetup
import kotlin.test.Test

class CouplingCliTest {

    @Test
    fun blankEnvironmentTokenWithoutStoredLoginIsAbsent() = asyncSetup(object : ScopeMint() {
    }) exercise {
        getAccessToken("  ") { null }
    } verify { token ->
        token.assertIsEqualTo(null)
    }

    @Test
    fun emptyEnvironmentTokenFallsBackToStoredLogin() = asyncSetup(object : ScopeMint() {
    }) exercise {
        getAccessToken("") { "stored" }
    } verify { token ->
        token.assertIsEqualTo("stored")
    }

    @Test
    fun rootWithoutLoginOffersHelp() = asyncSetup(object : ScopeMint() {
    }) exercise {
        CouplingCli { null }.test("")
    } verify { result ->
        result.statusCode.assertIsEqualTo(0, result.output)
        result.output.trim()
            .assertIsEqualTo("You are not currently logged in. Some functions will not work.\nRun `coupling login` to log in.")
    }

    @Test
    fun versionIsAvailable() = asyncSetup(object : ScopeMint() {
    }) exercise {
        cli().test("--version")
    } verify { result ->
        result.statusCode.assertIsEqualTo(0, result.output)
        result.output.trim()
            .assertIsEqualTo("coupling-cli version ${getEnv("COUPLING_VERSION")}")
    }
}
