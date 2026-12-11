package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.VoidResult
import com.zegreatrob.coupling.action.party.DeletePartyCommand
import com.zegreatrob.coupling.action.party.SavePartyCommand
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.action.DispatcherPipeCannon
import com.zegreatrob.testmints.async.asyncSetup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.test.Test

class DisposablePartyTest {
    @Test
    fun overlappingUsesOfOneFixtureOwnSeparateParties() = asyncSetup(PartyStore()) exercise {
        commands.withDisposableParty(existing) { first ->
            val duringOverlap = commands.withDisposableParty(existing) { second ->
                parties.keys.toSet() to setOf(existing.id, first.id, second.id)
            }
            Triple(duringOverlap, parties.keys.toSet(), setOf(existing.id, first.id))
        }
    } verify { (overlap, afterInnerCleanup, expectedSurvivors) ->
        val (presentDuringOverlap, expectedDuringOverlap) = overlap
        expectedDuringOverlap.size.assertIsEqualTo(3)
        presentDuringOverlap.assertIsEqualTo(expectedDuringOverlap)
        afterInnerCleanup.assertIsEqualTo(expectedSurvivors)
        parties.assertIsEqualTo(mapOf(existing.id to existing))
    }

    @Test
    fun failingUseCleansUpItsPartyAndPreservesTheFailure() = asyncSetup(PartyStore()) exercise {
        val failure = IllegalStateException("capture failed")
        val result = runCatching {
            commands.withDisposableParty(existing) { throw failure }
        }
        result.exceptionOrNull() to failure
    } verify { (actual, failure) ->
        actual.assertIsEqualTo(failure)
        parties.assertIsEqualTo(mapOf(existing.id to existing))
    }

    @Test
    fun cancelledUseLetsTheDeleteCommandFinish() = asyncSetup(PartyStore()) exercise {
        coroutineScope {
            val inUse = CompletableDeferred<PartyId>()
            val capture = launch {
                commands.withDisposableParty(existing) { party ->
                    inUse.complete(party.id)
                    awaitCancellation()
                }
            }
            val ownedId = inUse.await()
            val presentDuringCapture = parties.keys.toSet()
            capture.cancelAndJoin()
            presentDuringCapture to ownedId
        }
    } verify { (presentDuringCapture, ownedId) ->
        presentDuringCapture.assertIsEqualTo(setOf(existing.id, ownedId))
        parties.assertIsEqualTo(mapOf(existing.id to existing))
    }
}

private class PartyStore :
    SavePartyCommand.Dispatcher,
    DeletePartyCommand.Dispatcher {
    val existing = PartyDetails(PartyId("capture-fixture"), name = "Existing party")
    val parties = mutableMapOf(existing.id to existing)
    val commands = DispatcherPipeCannon(this)

    override suspend fun perform(command: SavePartyCommand): VoidResult {
        parties[command.party.id] = command.party
        return VoidResult.Accepted
    }

    override suspend fun perform(command: DeletePartyCommand): VoidResult {
        yield()
        parties.remove(command.partyId)
        return VoidResult.Accepted
    }
}
