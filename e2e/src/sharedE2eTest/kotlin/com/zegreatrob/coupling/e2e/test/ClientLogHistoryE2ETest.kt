package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncTestTemplate
import kotlinx.coroutines.await
import kotlin.test.Test

private class ClientLogContext(val browser: E2eBrowser, val party: PartyDetails)

private val clientLogParty = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}.extend<ClientLogContext> { browser, test ->
    sdk().withDisposableParty(PartyDetails(PartyId("client-log-history"), name = "Client Log History Party")) { party ->
        test(ClientLogContext(browser, party))
    }
}

class ClientLogHistoryE2ETest {
    @Test
    fun realActionLogsSurvivePageReloadAndRemainExportable() = clientLogParty {
        browser.goTo("/parties/")
        browser.waitForText("Party List")
        browser.evaluate(clearClientLogStorage)
    } exercise {
        browser.goTo("/parties/")
        browser.waitForText("Party List")
        val emittedEvent = browser.evaluate(storedClientLogRecords).firstOrNull { it.contains("\"command_action\"") }

        browser.goTo("/parties/")
        browser.waitForText("Party List")
        val eventsAfterReload = browser.evaluate(storedClientLogRecords).toList()

        browser.goTo("/${party.id.value}/developer-settings/")
        browser.waitForText("Developer settings")
        browser.button("Download client logs (JSONL)").click()
        val exportStatus = browser.evaluate(clientLogExportStatus)
        Triple(emittedEvent, eventsAfterReload, exportStatus)
    } verify { (emittedEvent, eventsAfterReload, exportStatus) ->
        (emittedEvent != null).assertIsEqualTo(true)
        emittedEvent.orEmpty().contains("\"clientVersion\"").assertIsEqualTo(true)
        eventsAfterReload.contains(emittedEvent.orEmpty()).assertIsEqualTo(true)
        exportStatus.startsWith("Download started.").assertIsEqualTo(true)
    }
}

private val clearClientLogStorage: () -> Unit = js(
    """(function() {
        Object.keys(localStorage).filter(key => key.startsWith('coupling:client-log:'))
            .forEach(key => localStorage.removeItem(key));
    })""",
)

private val storedClientLogRecords: () -> Array<String> = js(
    """(function() {
        return Object.keys(localStorage).filter(key => key.startsWith('coupling:client-log:record:'))
            .sort().map(key => localStorage.getItem(key)).filter(value => value !== null);
    })""",
)

private val clientLogExportStatus: () -> String = js(
    """(function() { return document.querySelector('[role="status"]').innerText; })""",
)
