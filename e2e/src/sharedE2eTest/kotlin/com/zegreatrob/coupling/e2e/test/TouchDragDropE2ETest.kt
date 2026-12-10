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
import com.zegreatrob.testmints.async.asyncTestTemplate
import kotlinx.coroutines.await
import kotools.types.collection.notEmptyListOf
import kotools.types.text.toNotBlankString
import kotlin.test.Test
import kotlin.time.Clock

internal class TouchDragContext(
    val party: PartyDetails,
    val dragOnPairAssignments: suspend (PartyId, TouchDragSource) -> PairAssignmentsView,
)

class TouchDragDropE2ETest {
    private val alexAndSamHoldThePinBesideJordanAndTaylor = asyncTestTemplate<suspend (PartyId, TouchDragSource) -> PairAssignmentsView> { test ->
        touchDragOnPairAssignments { drag -> test(drag) }.await()
    }.extend<TouchDragContext> { drag, test ->
        val sdk = sdk()
        sdk.withDisposableParty(PartyDetails(PartyId("touch-drag"), name = "Touch Drag")) { party ->
            val (alex, sam, jordan, taylor) = listOf("alex", "sam", "jordan", "taylor").map { id ->
                defaultPlayer.copy(id = PlayerId(id.toNotBlankString().getOrThrow()), name = id.replaceFirstChar(Char::uppercase))
            }
            val pin = Pin(PinId("touch-pin".toNotBlankString().getOrThrow()), name = "Touch Pin")
            listOf(alex, sam, jordan, taylor).forEach { sdk.fire(SavePlayerCommand(party.id, it)) }
            sdk.fire(SavePinCommand(party.id, pin))
            val pairs = notEmptyListOf(pairOf(alex, sam).withPins(setOf(pin)), pairOf(jordan, taylor).withPins())
            sdk.fire(SavePairAssignmentsCommand(party.id, PairingSet(PairingSetId.new(), Clock.System.now(), pairs)))
            test(TouchDragContext(party, drag))
        }
    }

    @Test
    fun touchDropSwapsPlayersBetweenPairs() = alexAndSamHoldThePinBesideJordanAndTaylor() exercise {
        dragOnPairAssignments(party.id, TouchDragSource.Player)
    } verify { view ->
        view.assertIsEqualTo(
            PairAssignmentsView(
                players = listOf(setOf("jordan", "sam"), setOf("alex", "taylor")),
                pins = listOf(setOf("touch-pin"), emptySet()),
                openActions = emptyList(),
            ),
        )
    }

    @Test
    fun touchDropMovesAnAssignedPinWithoutOpeningItsAction() = alexAndSamHoldThePinBesideJordanAndTaylor() exercise {
        dragOnPairAssignments(party.id, TouchDragSource.Pin)
    } verify { view ->
        view.assertIsEqualTo(
            PairAssignmentsView(
                players = listOf(setOf("alex", "sam"), setOf("jordan", "taylor")),
                pins = listOf(emptySet(), setOf("touch-pin")),
                openActions = emptyList(),
            ),
        )
    }
}
