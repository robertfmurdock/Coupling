package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.pairassignmentdocument.SavePairAssignmentsCommand
import com.zegreatrob.coupling.action.pairassignmentdocument.fire
import com.zegreatrob.coupling.action.party.SavePartyCommand
import com.zegreatrob.coupling.action.party.fire
import com.zegreatrob.coupling.action.player.SavePlayerCommand
import com.zegreatrob.coupling.action.player.fire
import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSet
import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSetId
import com.zegreatrob.coupling.model.pairassignmentdocument.pairOf
import com.zegreatrob.coupling.model.pairassignmentdocument.withPins
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer
import com.zegreatrob.coupling.sdk.CouplingSdkDispatcher
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.action.ActionCannon
import com.zegreatrob.testmints.async.asyncTestTemplate
import kotlinx.coroutines.await
import kotools.types.collection.notEmptyListOf
import kotools.types.text.toNotBlankString
import kotlin.test.Test
import kotlin.time.Clock

private class PairsContext(val sdk: ActionCannon<CouplingSdkDispatcher>, val browser: E2eBrowser, val party: PartyDetails) {
    val players = (1..5).map { number ->
        defaultPlayer.copy(
            id = PlayerId("pairs-player-$number".toNotBlankString().getOrThrow()),
            name = "player$number",
            callSignAdjective = "nimble",
            callSignNoun = "thimble",
        )
    }

    suspend fun savePairs() {
        val pairs = notEmptyListOf(pairOf(players[0], players[2]).withPins(), pairOf(players[4]).withPins())
        sdk.fire(SavePairAssignmentsCommand(party.id, PairingSet(PairingSetId.new(), Clock.System.now(), pairs)))
    }

    suspend fun openPairs() {
        browser.goTo("/${party.id.value}/pairAssignments/current/")
        browser.waitForText("Unpaired players")
        browser.evaluate(disableControlAnimations)
    }
}

private val pairsParty = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}.extend<PairsContext> { browser, test ->
    val sdk = sdk()
    sdk.withDisposableParty(PartyDetails(PartyId("pairs-page"), name = "Pairs Page Party")) { party ->
        val context = PairsContext(sdk, browser, party)
        context.players.forEach { sdk.fire(SavePlayerCommand(party.id, it)) }
        test(context)
    }
}

class PairAssignmentsPageE2ETest {
    @Test
    fun showsThePartyAndRoster() = pairsParty() exercise {
        openPairs()
        browser.readPartyCards() to browser.evaluate(unpairedNames).toList()
    } verify { (parties, names) ->
        parties.assertIsEqualTo(listOf(PartyCardView(party.id.value.toString(), party.name)))
        names.assertIsEqualTo(players.map { it.name })
    }

    @Test
    fun willLetYouAddPlayers() = pairsParty { openPairs() } exercise {
        browser.navigateBy { browser.link("Add Player!").click() }
    } verify { navigation ->
        navigation.assertIsEqualTo(Navigation("/${party.id.value}/player/new/", emptyList()))
    }

    @Test
    fun willLetYouEditAnExistingPlayer() = pairsParty { openPairs() } exercise {
        browser.navigateBy { browser.element("[data-player-roster='Unpaired players'] [data-player-id='pairs-player-1']").click() }
    } verify { navigation ->
        navigation.assertIsEqualTo(Navigation("/${party.id.value}/player/${players[0].id.value}/", emptyList()))
    }

    @Test
    fun willLetYouViewHistory() = pairsParty { openPairs() } exercise {
        browser.navigateBy { browser.link("History!").click() }
    } verify { navigation ->
        navigation.assertIsEqualTo(Navigation("/${party.id.value}/history/", emptyList()))
    }

    @Test
    fun willLetYouPrepareNewPairs() = pairsParty { openPairs() } exercise {
        browser.navigateBy { browser.link("Prepare to spin!").click() }
    } verify { navigation ->
        navigation.assertIsEqualTo(Navigation("/${party.id.value}/prepare/", emptyList()))
    }

    @Test
    fun willLetYouGoToTheStatsPage() = pairsParty { openPairs() } exercise {
        browser.navigateBy { browser.link("Statistics!").click() }
    } verify { navigation ->
        navigation.assertIsEqualTo(Navigation("/${party.id.value}/statistics", emptyList()))
    }

    @Test
    fun willLetYouGoToTheRetiredPlayersPage() = pairsParty { openPairs() } exercise {
        browser.navigateBy { browser.link("Retirees!").click() }
    } verify { navigation ->
        navigation.assertIsEqualTo(Navigation("/${party.id.value}/players/retired", emptyList()))
    }

    @Test
    fun willShowPlayersInCorrectPlaces() = pairsParty { savePairs() } exercise {
        openPairs()
        browser.evaluate(readAssignedPairs).toView(emptyList()) to browser.evaluate(unpairedNames).toList()
    } verify { (view, unpaired) ->
        view.players.assertIsEqualTo(listOf(setOf("pairs-player-1", "pairs-player-3"), setOf("pairs-player-5")))
        unpaired.assertIsEqualTo(listOf("player2", "player4"))
    }

    @Test
    fun whenThePartyHasCallSignsTurnedOffTheyDoNotDisplay() = pairsParty {
        savePairs()
        sdk.fire(SavePartyCommand(party.copy(callSignsEnabled = false)))
    } exercise {
        openPairs()
        browser.evaluate(callSigns).toList()
    } verify { signs ->
        signs.assertIsEqualTo(emptyList())
    }

    @Test
    fun whenThePartyHasCallSignsTurnedOnTheyDisplay() = pairsParty {
        savePairs()
        sdk.fire(SavePartyCommand(party.copy(callSignsEnabled = true)))
    } exercise {
        openPairs()
        browser.evaluate(callSigns).toList()
    } verify { signs ->
        signs.assertIsEqualTo(listOf("nimble thimble", "nimble thimble"))
    }
}

private val unpairedNames: () -> Array<String> = js(
    """(function() {
        const label = Array.from(document.querySelectorAll('*')).find(element =>
            element.textContent.trim() === 'Unpaired players' && element.children.length === 0);
        return label ? Array.from(label.parentElement.querySelectorAll('[data-player-id]'))
            .map(card => card.innerText.trim()) : [];
    })""",
)

private val callSigns: () -> Array<String> = js(
    """(function() { return Array.from(document.querySelectorAll('[data-call-sign]')).map(sign => sign.innerText.trim()); })""",
)
