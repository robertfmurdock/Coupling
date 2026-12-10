package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.wrapper.playwright.Locator
import com.zegreatrob.wrapper.playwright.Page
import com.zegreatrob.wrapper.playwright.findOne
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.promise
import org.w3c.dom.url.URL
import kotlin.js.Promise
import kotlin.js.json

internal fun drivePlayerConfig(
    test: suspend (PlayerConfigBrowser) -> Unit,
) = CoroutineScope(Dispatchers.Default).promise {
    withAuthenticatedPage { page ->
        val dialogs = mutableListOf<String>()
        page.native.asDynamic().on("dialog") { dialog: dynamic ->
            dialogs += dialog.message().unsafeCast<String>()
            dialog.accept()
        }
        test(PlaywrightPlayerConfigBrowser(page, dialogs))
    }
}

private class PlaywrightPlayerConfigBrowser(
    private val page: Page,
    private val dialogs: MutableList<String>,
) : PlayerConfigBrowser {
    override suspend fun goTo(partyId: PartyId, playerId: PlayerId) = open("/${partyId.value}/player/${playerId.value}")

    override suspend fun goToNew(partyId: PartyId) = open("/${partyId.value}/player/new")

    private suspend fun open(path: String): PlayerConfigView {
        page.goto(path)
        page.getByText(PLAYER_CONFIG_TITLE, exact = true)
            .findOne("player configuration title", timeoutMillis = 10_000)
            .waitForVisible(timeoutMillis = 10_000)
        return readView()
    }

    override suspend fun enterName(name: String) {
        page.getByRole("textbox", name = "Name", exact = true).fill(name)
    }

    override suspend fun enterCallSign(adjective: String, noun: String) {
        page.getByRole("combobox", name = "Call-Sign Adjective", exact = true).fill(adjective)
        page.getByRole("combobox", name = "Call-Sign Noun", exact = true).fill(noun)
    }

    override suspend fun selectBadge(name: String) {
        page.getByLabel("Badge", exact = true).native.asDynamic().selectOption(json("label" to name))
            .unsafeCast<Promise<Unit>>().await()
    }

    override suspend fun save(expectedRosterName: String) {
        val saveButton = page.getByRole("button", name = "Save", exact = true)
        saveButton.click()
        // An unsaved roster after the bounded wait is the observation, so the shared assertion reports it.
        waitUntil(PLAYER_CONFIG_SAVE_TIMEOUT_MILLIS.toLong()) {
            saveButton.isEnabled() && expectedRosterName in readView().rosterNames
        }
    }

    override suspend fun retire() = depart { page.getByRole("button", name = "Retire", exact = true).click() }

    override suspend fun leaveThroughPartyCard() = depart {
        page.locator("[data-party-id]").findOne("party card", timeoutMillis = 5_000).click()
    }

    private suspend fun depart(action: suspend () -> Unit): Departure {
        val startPath = currentPath()
        dialogs.clear()
        action()
        // A path that has not changed after the bounded wait is the observation, so the shared assertion reports it.
        waitUntil(PLAYER_CONFIG_DEPARTURE_TIMEOUT_MILLIS.toLong()) { currentPath() != startPath }
        return Departure(currentPath(), dialogs.toList())
    }

    private fun currentPath() = URL(page.url).pathname

    private suspend fun readView() = page.native.evaluate(readPlayerConfig).await().toView()
}

private suspend fun Locator.fill(value: String) = native.asDynamic().fill(value).unsafeCast<Promise<Unit>>().await()

private suspend fun Locator.isEnabled() = native.asDynamic().isEnabled().unsafeCast<Promise<Boolean>>().await()
