package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.testlogging.withTestDiagnostics
import com.zegreatrob.wrapper.playwright.Page
import com.zegreatrob.wrapper.playwright.findOne
import com.zegreatrob.wrapper.playwright.withPlaywrightPage
import kotlinx.coroutines.await

/**
 * Signs in a fresh Playwright context and runs [test] under the WDIO browser log policy, retaining a shareable trace
 * if it fails.
 */
internal suspend fun <T> withAuthenticatedPilotPage(test: suspend (Page) -> T): T {
    val storage = TestLogin.auth0Storage()
    val tokens = setOf(
        storage.asDynamic().auth0Cache.body.access_token as String,
        storage.asDynamic().auth0IdCache.id_token as String,
    )
    // Recording starts after Auth0 seeding so the trace omits the evaluated cache arguments.
    return withPlaywrightPage(failureTracePath = null) { page ->
        val browserLog = BrowserLogPolicy.listen(page)
        page.goto("/api/health")
        val hasNoAuth0IdToken: (String) -> Boolean = js("(key) => localStorage.getItem(key) === null")
        check(page.native.evaluate(hasNoAuth0IdToken, storage["idCacheKey"] as String).await()) {
            "Auth0 state leaked into a new Playwright context"
        }
        val seedAuth0Storage: (String) -> Unit = js(
            """
            (serializedStorage) => {
                const storage = JSON.parse(serializedStorage);
                sessionStorage.setItem('animationDisabled', 'true');
                sessionStorage.setItem('thirdPartyAvatarsDisabled', 'true');
                localStorage.setItem(storage.cacheKey, JSON.stringify(storage.auth0Cache));
                localStorage.setItem(storage.idCacheKey, JSON.stringify(storage.auth0IdCache));
            }
            """,
        )
        page.native.evaluate(seedAuth0Storage, JSON.stringify(storage)).await()
        page.goto("/")
        page.getByText("Party List", exact = true)
            .findOne("Party List title", timeoutMillis = 30_000)
            .waitForVisible(timeoutMillis = 30_000)
        browserLog.check()
        withShareableTrace(page, tokens, configuredTracePath()) {
            withTestDiagnostics({ browserLog.check() }) { test(page) }
        }
    }
}
