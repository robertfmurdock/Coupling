package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.wrapper.wdio.WebdriverBrowser
import com.zegreatrob.wrapper.wdio.WebdriverElement
import com.zegreatrob.wrapper.wdio.testing.library.RoleOptions
import com.zegreatrob.wrapper.wdio.testing.library.TestingLibraryBrowser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.promise
import kotlin.js.Promise

@JsName("browser")
private external object PilotBrowser {
    fun execute(script: () -> AssignedPairsSnapshot): Promise<AssignedPairsSnapshot>
}

internal fun touchDragInPilot(
    test: suspend (suspend (PartyId, TouchDragSource) -> PairAssignmentsView) -> Unit,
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
    test { partyId, source ->
        WebdriverBrowser.setLocation("/${partyId.value}/pairAssignments/new")
        WebdriverElement(".current-pair-assignments").waitToExist()
        val before = readView()
        prepareTouchSwap(source.selector)
        performTouchSwap(source.selector)
        // An unchanged view after the bounded wait is the observation, so the shared assertion reports it.
        runCatching { WebdriverBrowser.waitUntil({ readView() != before }, 2000, "touch drop result") }
        readView()
    }
    checkLogs()
}

private suspend fun readView() = PilotBrowser.execute(readAssignedPairs).await().toView(
    openActions = listOf(SWAP_ACTION, MOVE_ACTION).filter {
        TestingLibraryBrowser.queryByRole("button", RoleOptions(it)).isPresent()
    },
)
