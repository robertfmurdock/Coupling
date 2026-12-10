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
private external object PairAssignmentsBrowser {
    fun execute(script: () -> AssignedPairsSnapshot): Promise<AssignedPairsSnapshot>
}

internal fun touchDragOnPairAssignments(
    test: suspend (suspend (PartyId, TouchDragSource) -> PairAssignmentsView) -> Unit,
) = CoroutineScope(Dispatchers.Default).promise {
    withSignedInE2eTest {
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
    }
}

private suspend fun readView() = PairAssignmentsBrowser.execute(readAssignedPairs).await().toView(
    openActions = listOf(SWAP_ACTION, MOVE_ACTION).filter {
        TestingLibraryBrowser.queryByRole("button", RoleOptions(it)).isPresent()
    },
)
