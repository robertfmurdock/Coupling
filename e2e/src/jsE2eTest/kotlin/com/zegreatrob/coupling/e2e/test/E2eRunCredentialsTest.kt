package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.yield
import kotlin.js.json
import kotlin.test.Test

class E2eRunCredentialsTest {
    @Test
    fun browserAndSdkShareOneTokenForTheRun() = asyncSetup(object {
        var requests = 0
        val credentials = E2eRunCredentials {
            requests++
            json("auth0Cache" to json("body" to json("access_token" to "run-token")))
        }
    }) exercise {
        val firstBrowserStorage = credentials.auth0Storage()
        val sdkToken = credentials.accessToken()
        val secondBrowserStorage = credentials.auth0Storage()
        Triple(firstBrowserStorage === secondBrowserStorage, sdkToken, requests)
    } verify { observed ->
        observed.assertIsEqualTo(Triple(true, "run-token", 1))
    }

    @Test
    fun overlappingBrowserAndSdkRequestsShareTheAllocation() = asyncSetup(object {
        var requests = 0
        val released = CompletableDeferred<Unit>()
        val credentials = E2eRunCredentials {
            requests++
            released.await()
            json("auth0Cache" to json("body" to json("access_token" to "run-token")))
        }
    }) exercise {
        coroutineScope {
            val browser = async { credentials.auth0Storage() }
            yield()
            val sdk = async { credentials.accessToken() }
            yield()
            released.complete(Unit)
            browser.await()
            sdk.await() to requests
        }
    } verify { observed ->
        observed.assertIsEqualTo("run-token" to 1)
    }

    @Test
    fun rejectedAllocationIsNotRetriedWithinTheRun() = asyncSetup(object {
        var requests = 0
        val failure = IllegalStateException("token rejected")
        val credentials = E2eRunCredentials {
            requests++
            throw failure
        }
    }) exercise {
        val browserFailure = runCatching { credentials.auth0Storage() }.exceptionOrNull()
        val sdkFailure = runCatching { credentials.accessToken() }.exceptionOrNull()
        Triple(browserFailure === failure, sdkFailure === failure, requests)
    } verify { observed ->
        observed.assertIsEqualTo(Triple(true, true, 1))
    }
}
