package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.pairassignmentdocument.SavePairAssignmentsCommand
import com.zegreatrob.coupling.action.pairassignmentdocument.fire
import com.zegreatrob.coupling.action.pin.SavePinCommand
import com.zegreatrob.coupling.action.pin.fire
import com.zegreatrob.coupling.action.player.SavePlayerCommand
import com.zegreatrob.coupling.action.player.fire
import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSet
import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSetId
import com.zegreatrob.coupling.model.pairassignmentdocument.pairOf
import com.zegreatrob.coupling.model.pairassignmentdocument.withPins
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.pin.Pin
import com.zegreatrob.coupling.model.pin.PinId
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

private class SpinContext(val sdk: ActionCannon<CouplingSdkDispatcher>, val browser: E2eBrowser, val party: PartyDetails) {
    val players = (1..5).map { number ->
        defaultPlayer.copy(id = PlayerId("spin-player-$number".toNotBlankString().getOrThrow()), name = "Player$number")
    }
    val pin = Pin(PinId("spin-pin".toNotBlankString().getOrThrow()), name = "e2e-pin")

    suspend fun prepare() {
        browser.goTo("/${party.id.value}/prepare/")
        browser.waitForText("Please select players to spin.")
        browser.evaluate(disableButtonAnimation)
    }

    suspend fun spin(): Navigation {
        val navigation = browser.navigateBy { browser.button("Spin!").click() }
        browser.element(".current-pair-assignments").waitForVisible()
        return navigation
    }
}

private val spinParty = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}.extend<SpinContext> { browser, test ->
    val sdk = sdk()
    sdk.withDisposableParty(PartyDetails(PartyId("prepare-spin"), name = "Spin Party")) { party ->
        val context = SpinContext(sdk, browser, party)
        context.players.forEach { sdk.fire(SavePlayerCommand(party.id, it)) }
        sdk.fire(SavePinCommand(party.id, context.pin))
        test(context)
    }
}

class PrepareToSpinPageE2ETest {
    @Test
    fun withNoHistory() = spinParty() exercise {
        prepare()
        browser.evaluate(spinPlayerNames).toList()
    } verify { names ->
        names.assertIsEqualTo(players.map { it.name })
    }

    @Test
    fun spinningWithAllPlayersOnWillGetAllPlayersBack() = spinParty {
        prepare()
        browser.button("All in!").click()
    } exercise {
        val navigation = spin()
        navigation to browser.evaluate(readAssignedPairs).toView(emptyList())
    } verify { (navigation, view) ->
        navigation.assertIsEqualTo(Navigation("/${party.id.value}/pairAssignments/new", emptyList()))
        view.players.size.assertIsEqualTo(3)
        view.players.flatten().toSet().assertIsEqualTo(players.map { it.id.value.toString() }.toSet())
    }

    @Test
    fun cardActionsSwapPlayersAndMovePinsAndPersistAfterReload() = spinParty {
        val pairs = notEmptyListOf(
            pairOf(players[0], players[1]).withPins(setOf(pin)),
            pairOf(players[2], players[3]).withPins(),
        )
        sdk.fire(SavePairAssignmentsCommand(party.id, PairingSet(PairingSetId.new(), Clock.System.now(), pairs)))
        browser.goTo("/${party.id.value}/pairAssignments/new")
        browser.element(".current-pair-assignments").waitForVisible()
        browser.evaluate(disableButtonAnimation)
    } exercise {
        browser.button(players[0].name).click()
        browser.button("Swap with…").click()
        browser.button(players[2].name).click()
        browser.button(pin.name).click()
        browser.button("Move to…").click()
        browser.button("Move ${pin.name} to ${players[0].name} and ${players[3].name}").click()
        val navigation = browser.navigateBy { browser.button("Save!").click() }
        browser.goTo("/${party.id.value}/pairAssignments/current/")
        browser.element(".current-pair-assignments").waitForVisible()
        navigation to browser.evaluate(readAssignedPairs).toView(emptyList())
    } verify { (navigation, view) ->
        navigation.dialogs.assertIsEqualTo(emptyList())
        view.assertIsEqualTo(
            PairAssignmentsView(
                players = listOf(setOf("spin-player-3", "spin-player-2"), setOf("spin-player-1", "spin-player-4")),
                pins = listOf(emptySet(), setOf("spin-pin")),
                openActions = emptyList(),
            ),
        )
    }

    @Test
    fun whenTwoPlayersAreEnabledSpinWillYieldOnePairAndSavingPersistsThePair() = spinParty {
        prepare()
        browser.button("All out!").click()
        browser.element("[data-player-id='spin-player-2'] img").click()
        browser.element("[data-player-id='spin-player-5'] img").click()
    } exercise {
        val spinNavigation = spin()
        val before = browser.evaluate(readAssignedPairs).toView(emptyList())
        val unpairedBefore = browser.evaluate(unpairedPlayerIds).toList().sorted()
        val saveNavigation = browser.navigateBy { browser.button("Save!").click() }
        browser.element(".current-pair-assignments").waitForVisible()
        Triple(spinNavigation, before to unpairedBefore, saveNavigation to browser.evaluate(readAssignedPairs).toView(emptyList()))
    } verify { (spinNavigation, initial, saved) ->
        spinNavigation.dialogs.assertIsEqualTo(emptyList())
        saved.first.dialogs.assertIsEqualTo(emptyList())
        initial.first.players.assertIsEqualTo(listOf(setOf("spin-player-2", "spin-player-5")))
        initial.second.assertIsEqualTo(listOf("spin-player-1", "spin-player-3", "spin-player-4"))
        saved.second.players.assertIsEqualTo(initial.first.players)
        browser.evaluate(unpairedPlayerIds).toList().sorted().assertIsEqualTo(listOf("spin-player-1", "spin-player-3", "spin-player-4"))
    }

    @Test
    fun whenPinIsEnabledSpinWillIncludePinInAssignment() = spinParty {
        prepare()
        browser.button("All in!").click()
    } exercise {
        val navigation = spin()
        navigation to browser.evaluate(readAssignedPairs).toView(emptyList())
    } verify { (navigation, view) ->
        navigation.dialogs.assertIsEqualTo(emptyList())
        view.pins.flatten().assertIsEqualTo(listOf("spin-pin"))
    }

    @Test
    fun whenPinIsDisabledSpinWillExcludePinFromAssignment() = spinParty {
        prepare()
        browser.button("All in!").click()
        browser.element("[data-selected-pins] [data-pin-button]").click()
    } exercise {
        val navigation = spin()
        navigation to browser.evaluate(readAssignedPairs).toView(emptyList())
    } verify { (navigation, view) ->
        navigation.dialogs.assertIsEqualTo(emptyList())
        view.pins.flatten().assertIsEqualTo(emptyList())
    }
}

private val spinPlayerNames: () -> Array<String> = js(
    """(function() { return Array.from(document.querySelectorAll('[data-player-id]')).map(card => card.innerText); })""",
)

private val unpairedPlayerIds: () -> Array<String> = js(
    """(function() {
        const label = Array.from(document.querySelectorAll('*')).find(element =>
            element.textContent.trim() === 'Unpaired players' && element.children.length === 0);
        return label ? Array.from(label.parentElement.querySelectorAll('[data-player-id]'))
            .map(card => card.getAttribute('data-player-id')) : [];
    })""",
)

// Pulsating controls and their animated parents never become stable for Playwright's real pointer click.
private val disableButtonAnimation: () -> Unit = js(
    """(function() {
        const style = document.createElement('style');
        style.textContent = '* { animation: none !important; }';
        document.head.appendChild(style);
    })""",
)
