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
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import kotlinx.coroutines.await
import kotools.types.collection.notEmptyListOf
import kotools.types.text.toNotBlankString
import kotlin.js.Promise
import kotlin.test.Test
import kotlin.time.Clock

internal enum class TouchDragSource(val selector: String) {
    Player("[data-player-id]"),
    Pin("[data-pin-button]"),
}

internal data class PairAssignmentsView(
    val players: List<Set<String>>,
    val pins: List<Set<String>>,
    val openActions: List<String>,
)

internal const val SWAP_ACTION = "Swap with…"
internal const val MOVE_ACTION = "Move to…"

internal external interface AssignedPairsSnapshot {
    val players: Array<Array<String>>
    val pins: Array<Array<String>>
}

internal fun AssignedPairsSnapshot.toView(openActions: List<String>) = PairAssignmentsView(
    players = players.map(Array<String>::toSet),
    pins = pins.map(Array<String>::toSet),
    openActions = openActions,
)

internal val readAssignedPairs: () -> AssignedPairsSnapshot = js(
    """(function() {
        const pairs = Array.from(document.querySelectorAll('[data-assigned-pair]'));
        const ids = (pair, selector, attribute) =>
            Array.from(pair.querySelectorAll(selector)).map(element => element.getAttribute(attribute));
        return {
            players: pairs.map(pair => ids(pair, '[data-player-id]', 'data-player-id')),
            pins: pairs.map(pair => ids(pair, '[data-pin-button]', 'data-pin-button')),
        };
    })""",
)

class TouchDragDropPilotTest {
    @Test
    fun touchDropSwapsPlayersBetweenPairsInThePilot() = touchDrag(TouchDragSource.Player) { players, pin ->
        PairAssignmentsView(
            players = listOf(setOf(players[2], players[1]), setOf(players[0], players[3])),
            pins = listOf(setOf(pin), emptySet()),
            openActions = emptyList(),
        )
    }

    @Test
    fun touchDropMovesAnAssignedPinInThePilot() = touchDrag(TouchDragSource.Pin) { players, pin ->
        PairAssignmentsView(
            players = listOf(setOf(players[0], players[1]), setOf(players[2], players[3])),
            pins = listOf(emptySet(), setOf(pin)),
            openActions = emptyList(),
        )
    }

    private fun touchDrag(
        source: TouchDragSource,
        expected: (players: List<String>, pin: String) -> PairAssignmentsView,
    ): Promise<Unit> = touchDragInPilot { dragOnPairAssignments ->
        val sdk = sdk()
        sdk.withDisposableParty(PartyDetails(PartyId("touch-drag-pilot"), name = "Touch Drag Pilot")) { party ->
            val players = (1..4).map { number ->
                defaultPlayer.copy(
                    id = PlayerId("touch-pilot-player-$number".toNotBlankString().getOrThrow()),
                    name = "Touch Player $number",
                )
            }
            val pin = Pin(PinId.new(), name = "touch-pilot-pin")
            val result = asyncSetup(party) {
                players.forEach { sdk.fire(SavePlayerCommand(id, it)) }
                sdk.fire(SavePinCommand(id, pin))
                sdk.fire(
                    SavePairAssignmentsCommand(
                        id,
                        PairingSet(
                            id = PairingSetId.new(),
                            date = Clock.System.now(),
                            pairs = notEmptyListOf(
                                pairOf(players[0], players[1]).withPins(setOf(pin)),
                                pairOf(players[2], players[3]).withPins(),
                            ),
                        ),
                    ),
                )
            } exercise {
                dragOnPairAssignments(id, source)
            } verify { view ->
                view.assertIsEqualTo(expected(players.map { it.id.value.toString() }, pin.id.value.toString()))
            }
            result.unsafeCast<Promise<Unit>>().await()
        }
    }
}
