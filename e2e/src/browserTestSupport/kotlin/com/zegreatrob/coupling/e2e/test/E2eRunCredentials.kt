package com.zegreatrob.coupling.e2e.test

import kotlin.js.Json

internal class E2eRunCredentials(private val request: suspend () -> Json) {
    private val storage by lazyDeferred { request() }

    suspend fun auth0Storage(): Json = storage.await()

    suspend fun accessToken(): String = auth0Storage().asDynamic().auth0Cache.body.access_token as String
}
