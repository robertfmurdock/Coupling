package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.wrapper.playwright.findOne
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.promise
import kotlin.js.Promise

internal fun readRetiredPlayersInPilot(
    test: suspend (suspend (PartyId) -> RetiredPlayersView) -> Unit,
) = CoroutineScope(Dispatchers.Default).promise {
    withAuthenticatedPilotPage { page ->
        test { partyId ->
            page.goto("/${partyId.value}/players/retired")
            page.getByText("Retired Players", exact = true)
                .findOne("Retired Players title", timeoutMillis = 5_000)
                .waitForVisible(timeoutMillis = 5_000)
            val cards = page.locator("[data-player-id]")
            val party = page.locator("[data-party-id]").findOne("party card", timeoutMillis = 5_000)
            val playerNames = cards.native.asDynamic().allInnerTexts().unsafeCast<Promise<Array<String>>>().await()
            val partyName = party.native.asDynamic().innerText().unsafeCast<Promise<String>>().await()
            RetiredPlayersView(playerNames.toList(), partyName)
        }
    }
}
