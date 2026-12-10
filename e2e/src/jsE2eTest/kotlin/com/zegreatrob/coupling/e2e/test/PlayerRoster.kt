package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.e2e.test.webdriverio.BrowserSyntax
import com.zegreatrob.wrapper.wdio.WebdriverElementArray
import com.zegreatrob.wrapper.wdio.testing.library.RoleOptions
import com.zegreatrob.wrapper.wdio.testing.library.TestingLibraryBrowser

object PlayerCard : BrowserSyntax {
    const val PLAYER_LOCATOR = "[data-player-id]"
    val playerElements get() = WebdriverElementArray(PLAYER_LOCATOR)
    const val ICON_LOCATOR = "img"
}

object PlayerRoster {
    suspend fun element(rosterLabel: String = "Players") = TestingLibraryBrowser.getByText(rosterLabel).parentElement()

    suspend fun getPlayerElements(playerRosterLabel: String) = TestingLibraryBrowser.getByText(playerRosterLabel)
        .parentElement()
        .all(PlayerCard.playerElements.selector)

    suspend fun getAddPlayerButton() = TestingLibraryBrowser.queryByRole("link", RoleOptions("Add Player!"))
}
