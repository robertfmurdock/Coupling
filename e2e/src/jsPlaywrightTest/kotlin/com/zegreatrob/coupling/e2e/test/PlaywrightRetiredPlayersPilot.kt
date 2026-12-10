package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.testlogging.withTestDiagnostics
import com.zegreatrob.wrapper.playwright.findOne
import com.zegreatrob.wrapper.playwright.withPlaywrightPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.promise
import kotlin.js.Promise

internal fun readRetiredPlayersInPilot(
    test: suspend (suspend (PartyId) -> RetiredPlayersView) -> Unit,
) = CoroutineScope(Dispatchers.Default).promise {
    val storage = TestLogin.auth0Storage()
    val tokens = setOf(
        storage.asDynamic().auth0Cache.body.access_token as String,
        storage.asDynamic().auth0IdCache.id_token as String,
    )
    // Recording starts after Auth0 seeding so the trace omits the evaluated cache arguments.
    withPlaywrightPage(failureTracePath = null) { page ->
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
            withTestDiagnostics({ browserLog.check() }) {
                test { partyId ->
                    page.goto("/${partyId.value}/players/retired")
                    page.getByText("Retired Players", exact = true)
                        .findOne("Retired Players title", timeoutMillis = 5_000)
                        .waitForVisible(timeoutMillis = 5_000)
                    page.native.evaluate(js("() => console.warn('CI experiment warning')").unsafeCast<() -> Unit>()).await()
                    val cards = page.locator("[data-player-id]")
                    val party = page.locator("[data-party-id]").findOne("party card", timeoutMillis = 5_000)
                    val playerNames = cards.native.asDynamic().allInnerTexts().unsafeCast<Promise<Array<String>>>().await()
                    val partyName = party.native.asDynamic().innerText().unsafeCast<Promise<String>>().await()
                    RetiredPlayersView(playerNames.toList(), partyName)
                }
            }
        }
    }
}
