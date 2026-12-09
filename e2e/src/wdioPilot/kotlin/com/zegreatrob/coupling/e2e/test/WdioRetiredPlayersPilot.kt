package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.wrapper.wdio.WebdriverBrowser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.promise
import kotlin.js.Promise

internal fun readRetiredPlayersInPilot(
    test: suspend (suspend (PartyId) -> RetiredPlayersView) -> Unit,
) = CoroutineScope(Dispatchers.Default).promise {
    WebdriverBrowser.setUrl("")
    js(
        """
            browser.execute(function() {
                sessionStorage.setItem('animationDisabled', 'true');
                sessionStorage.setItem('thirdPartyAvatarsDisabled', 'true');
            });
        """,
    ).unsafeCast<Promise<Unit>>().await()
    TestLogin.login()
    test { partyId ->
        RetiredPlayersPage.goTo(partyId)
        RetiredPlayersView(PlayerCard.playerElements.map { it.text() }.toList(), PartyCard.element.text())
    }
    checkLogs()
}
