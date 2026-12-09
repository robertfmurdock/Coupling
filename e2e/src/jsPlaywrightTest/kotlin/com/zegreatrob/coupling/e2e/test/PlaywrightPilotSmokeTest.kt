package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.wrapper.playwright.playwrightSetup
import kotlinx.coroutines.await
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaywrightPilotSmokeTest {
    @Test
    fun opensTheLocalExpressHealthEndpointOverHttps() = playwrightSetup { page -> page } exercise {
        val response = native.goto("/api/health").await()
        response.asDynamic().status() as Int
    } verify { status ->
        assertEquals("https://localhost/api/health", url)
        assertEquals(200, status)
    }
}
