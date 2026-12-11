package com.zegreatrob.coupling.sdk

import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import kotlin.test.Test

class AuthenticationEndpointTest {
    @Test
    fun undecodableBearerTokenIsUnauthorized() = asyncSetup {
    } exercise {
        generalPurposeClient.post("https://localhost/api/graphql") {
            header("Authorization", "Bearer invalid-synthetic")
        }
    } verify { response ->
        response.status.value.assertIsEqualTo(401)
        response.bodyAsText().assertIsEqualTo("Unauthorized")
    }
}
