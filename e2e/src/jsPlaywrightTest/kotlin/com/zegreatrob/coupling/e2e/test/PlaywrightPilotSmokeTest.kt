package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.wrapper.playwright.playwrightSetup
import kotlinx.coroutines.await
import kotlin.test.Test

class PlaywrightPilotSmokeTest {
    @Test
    fun opensTheLocalExpressHealthEndpointOverHttps() = playwrightSetup { page -> page } exercise {
        val response = native.goto("/api/health").await()
        response.asDynamic().status() as Int
    } verify { status ->
        url.assertIsEqualTo("https://localhost/api/health")
        status.assertIsEqualTo(200)
    }
}
