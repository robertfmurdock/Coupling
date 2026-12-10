package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.e2e.external.jwtDecode
import com.zegreatrob.coupling.e2e.test.webdriverio.BrowserSyntax
import com.zegreatrob.wrapper.wdio.WebdriverBrowser
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.forms.submitForm
import io.ktor.http.Parameters
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.await
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlin.js.Date
import kotlin.js.Json
import kotlin.js.Promise
import kotlin.js.json
import kotlin.math.floor

object TestLogin : BrowserSyntax {

    internal val runCredentials = E2eRunCredentials { requestAuth0Storage() }

    suspend fun login(afterLogin: suspend () -> Unit = { PartyListPage.waitForPage() }) {
        setAuth0CacheInLocalStorage(auth0Storage())
        WebdriverBrowser.setUrl("")
        afterLogin()
    }

    internal suspend fun auth0Storage(): Json = runCredentials.auth0Storage()

    private suspend fun requestAuth0Storage(): Json {
        val client = HttpClient(createE2eKtorEngine()) {
            install(ContentNegotiation) {
                json()
            }
        }
        val audience = "https://localhost/api"
        val scope = "openid profile email offline_access"
        val clientId = "rchtRQh3yX5akg1xHMq7OomWyXBhJOYg"
        val clientSecret = Process.getEnv("AUTH0_CLIENT_SECRET") ?: ""
        val result = client.submitForm(
            url = "https://zegreatrob.us.auth0.com/oauth/token",
            formParameters = Parameters.build {
                append("grant_type", "password")
                append("username", PRIMARY_AUTHORIZED_USERNAME)
                append("password", primaryTestPassword)
                append("audience", audience)
                append("scope", scope)
                append("client_id", clientId)
                append("client_secret", clientSecret)
            },
        ).body<JsonObject>()
        val accessToken = checkNotNull(result["access_token"]) {
            "Auth0 token request failed: ${result["error"]?.jsonPrimitive?.content ?: "missing access token"}"
        }.jsonPrimitive.content
        val idToken = result["id_token"]!!.jsonPrimitive.content
        val expiresIn = result["expires_in"]!!.jsonPrimitive.int

        val key = "@@auth0spajs@@::$clientId::$audience::$scope"
        val auth0Cache = json(
            "body" to json(
                "access_token" to accessToken,
                "audience" to audience,
                "client_id" to clientId,
                "expires_in" to expiresIn,
                "scope" to scope,
                "token_type" to "Bearer",
            ),
            "expiresAt" to (floor(Date.now() / 1000) + expiresIn),
        )
        val idCacheKey = "@@auth0spajs@@::$clientId::@@user@@"
        val auth0IdCache = json(
            "id_token" to idToken,
            "decodedToken" to json(
                "user" to jwtDecode(idToken),
                "claims" to json("__raw" to idToken),
            ),
        )

        return json(
            "cacheKey" to key,
            "auth0Cache" to auth0Cache,
            "idCacheKey" to idCacheKey,
            "auth0IdCache" to auth0IdCache,
        )
    }

    private suspend fun setAuth0CacheInLocalStorage(storage: Json) {
        @Suppress("UNUSED_VARIABLE")
        val storageStuff = JSON.stringify(storage)

        js(
            """
                browser.execute(function(nothing) {
                    var result = JSON.parse(nothing)
                    window.localStorage.setItem(result.cacheKey, JSON.stringify(result.auth0Cache));
                    window.localStorage.setItem(result.idCacheKey, JSON.stringify(result.auth0IdCache));
                    }, storageStuff);
    """,
        ).unsafeCast<Promise<Unit>>()
            .await()
    }
}
