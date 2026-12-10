package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.wrapper.wdio.WebdriverBrowser
import com.zegreatrob.wrapper.wdio.browser
import com.zegreatrob.wrapper.wdio.testing.library.RoleOptions
import com.zegreatrob.wrapper.wdio.testing.library.TestingLibraryBrowser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.promise
import kotlin.js.Promise

internal fun drivePlayerConfig(
    test: suspend (PlayerConfigBrowser) -> Unit,
) = CoroutineScope(Dispatchers.Default).promise {
    withSignedInE2eTest {
        val dialogs = mutableListOf<String>()
        val acceptDialog: (dynamic) -> Promise<Any?> = { dialog ->
            dialogs += dialog.message().unsafeCast<String>()
            dialog.accept().unsafeCast<Promise<Any?>>()
        }
        browser.on("dialog", acceptDialog)
        try {
            test(WdioPlayerConfigBrowser(dialogs))
        } finally {
            browser.removeListener("dialog", acceptDialog)
        }
    }
}

private class WdioPlayerConfigBrowser(private val dialogs: MutableList<String>) : PlayerConfigBrowser {
    override suspend fun goTo(partyId: PartyId, playerId: PlayerId) = open("/${partyId.value}/player/${playerId.value}")

    override suspend fun goToNew(partyId: PartyId) = open("/${partyId.value}/player/new")

    private suspend fun open(path: String): PlayerConfigView {
        WebdriverBrowser.setLocation(path)
        WebdriverBrowser.waitUntil({ TestingLibraryBrowser.getByText(PLAYER_CONFIG_TITLE).isDisplayed() })
        return readView()
    }

    override suspend fun enterName(name: String) {
        // WDIO's clearValue doesn't reach React, so an empty name is entered as a blank one.
        if (name.isEmpty()) textbox("Name").clearSetValue(" ")
        textbox("Name").clearSetValue(name)
    }

    override suspend fun enterCallSign(adjective: String, noun: String) {
        combobox("Call-Sign Adjective").clearSetValue(adjective)
        combobox("Call-Sign Noun").clearSetValue(noun)
    }

    override suspend fun selectBadge(name: String) {
        TestingLibraryBrowser.getByRole("option", RoleOptions(name = name)).click()
    }

    override suspend fun save(expectedRosterName: String) {
        ConfigForm.saveButton().click()
        // An unsaved roster after the bounded wait is the observation, so the shared assertion reports it.
        runCatching {
            WebdriverBrowser.waitUntil(
                { ConfigForm.saveButton().isEnabled() && expectedRosterName in readView().rosterNames },
                PLAYER_CONFIG_SAVE_TIMEOUT_MILLIS,
                "player config save",
            )
        }
    }

    override suspend fun retire() = depart { ConfigForm.retireButton().click() }

    override suspend fun leaveThroughPartyCard() = depart { PartyCard.element.click() }

    private suspend fun depart(action: suspend () -> Unit): Departure {
        val startPath = currentPath()
        dialogs.clear()
        action()
        // A path that has not changed after the bounded wait is the observation, so the shared assertion reports it.
        runCatching {
            WebdriverBrowser.waitUntil({ currentPath() != startPath }, PLAYER_CONFIG_DEPARTURE_TIMEOUT_MILLIS, "player config departure")
        }
        return Departure(currentPath(), dialogs.toList())
    }

    private suspend fun currentPath() = WebdriverBrowser.currentUrl().pathname

    private suspend fun textbox(name: String) = TestingLibraryBrowser.getByRole("textbox", RoleOptions(name = name))

    private suspend fun combobox(name: String) = TestingLibraryBrowser.getByRole("combobox", RoleOptions(name = name))

    private suspend fun readView() = WebdriverBrowser.execute(null, readPlayerConfig.unsafeCast<(dynamic) -> dynamic>())
        .unsafeCast<PlayerConfigSnapshot>()
        .toView()
}
