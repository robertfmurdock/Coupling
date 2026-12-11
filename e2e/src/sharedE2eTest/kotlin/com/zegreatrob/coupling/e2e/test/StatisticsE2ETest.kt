package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.player.DeletePlayerCommand
import com.zegreatrob.coupling.action.player.SavePlayerCommand
import com.zegreatrob.coupling.action.player.fire
import com.zegreatrob.coupling.e2e.test.CouplingLogin.sdk
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer
import com.zegreatrob.coupling.sdk.CouplingSdkDispatcher
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.action.ActionCannon
import com.zegreatrob.testmints.async.asyncTestTemplate
import kotlinx.coroutines.await
import kotools.types.text.toNotBlankString
import kotlin.test.Test

private class StatisticsContext(val sdk: ActionCannon<CouplingSdkDispatcher>, val browser: E2eBrowser, val party: PartyDetails) {
    val players = (1..6).map { number ->
        defaultPlayer.copy(
            id = PlayerId("player-$number".toNotBlankString().getOrThrow()),
            name = "Player $number",
            email = "player-$number@example.test",
        )
    }

    suspend fun open() {
        browser.goTo("/${party.id.value}/statistics")
        browser.waitForText("Spins Until Full Rotation:")
    }
}

private val statisticsParty = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}.extend<StatisticsContext> { browser, test ->
    val sdk = sdk()
    sdk.withDisposableParty(PartyDetails(PartyId("statistics"), name = "Statistics Party")) { party ->
        test(StatisticsContext(sdk, browser, party))
    }
}

class StatisticsE2ETest {
    @Test
    fun pageShowsImportantElements() = statisticsParty {
        players.forEach { sdk.fire(SavePlayerCommand(party.id, it)) }
    } exercise {
        open()
        waitUntil(5_000) { browser.evaluate(statisticsSnapshot).pairReports == 15 }
        browser.evaluate(statisticsSnapshot)
    } verify { view ->
        view.partyName.assertIsEqualTo(party.name)
        view.rotation.assertIsEqualTo("5")
        view.pairReports.assertIsEqualTo(15)
    }

    @Test
    fun pageDoesNotIncludeRetiredPlayers() = statisticsParty {
        players.take(2).forEach { sdk.fire(SavePlayerCommand(party.id, it)) }
        sdk.fire(DeletePlayerCommand(party.id, players[0].id))
    } exercise {
        open()
        waitUntil(5_000) { browser.evaluate(statisticsSnapshot).playerNames.count { it == players[1].name } >= 2 }
        browser.evaluate(statisticsSnapshot)
    } verify { view ->
        view.partyName.assertIsEqualTo(party.name)
        view.rotation.assertIsEqualTo("1")
        view.playerNames.toList().sorted().assertIsEqualTo(listOf(players[1].name, players[1].name))
    }
}

private external interface StatisticsSnapshot {
    val partyName: String?
    val rotation: String?
    val pairReports: Int
    val playerNames: Array<String>
}

// A single bulk read preserves the exact visible card collection, including both heatmap axes.
private val statisticsSnapshot: () -> StatisticsSnapshot = js(
    """(function() {
        const visible = element => element && element.getClientRects().length > 0 &&
            getComputedStyle(element).visibility !== 'hidden';
        const label = Array.from(document.querySelectorAll('*')).find(element =>
            element.textContent.trim() === 'Spins Until Full Rotation:' && element.children.length === 0);
        const stats = Array.from(document.querySelectorAll('*')).filter(element =>
            element.textContent.trim() === 'Stats' && element.children.length === 0 && visible(element));
        const party = document.querySelector('[data-party-id]');
        const rotation = label && label.nextElementSibling;
        return {
            partyName: visible(party) ? party.innerText : null,
            rotation: visible(label) && visible(rotation) ? rotation.innerText.trim() : null,
            pairReports: stats.length,
            playerNames: Array.from(document.querySelectorAll('[data-player-id]'))
                .filter(visible)
                .map(card => card.innerText.trim()),
        };
    })""",
)
