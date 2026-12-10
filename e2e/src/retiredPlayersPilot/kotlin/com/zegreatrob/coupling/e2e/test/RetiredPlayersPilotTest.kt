package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.player.DeletePlayerCommand
import com.zegreatrob.coupling.action.player.SavePlayerCommand
import com.zegreatrob.coupling.action.player.fire
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import kotlinx.coroutines.await
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotools.types.text.toNotBlankString
import kotlin.js.Promise
import kotlin.test.Test
import kotlin.time.TimeSource

internal data class RetiredPlayersView(val playerNames: List<String>, val partyName: String)

class RetiredPlayersPilotTest {
    @Test
    fun showsTheRetiredPlayersInThePilot() = browseRetiredPlayers(retiredPlayerNumbers = setOf(1, 2, 4))

    @Test
    fun showsNoCardsWhenNoPlayersAreRetiredInThePilot() = browseRetiredPlayers(retiredPlayerNumbers = emptySet())

    private fun browseRetiredPlayers(retiredPlayerNumbers: Set<Int>): Promise<Unit> {
        val browserSetup = TimeSource.Monotonic.markNow()
        return readRetiredPlayersInPilot { readPage ->
            println("Retired-player pilot browser setup: ${browserSetup.elapsedNow().inWholeMilliseconds} ms")
            exerciseRetiredPlayers(retiredPlayerNumbers, readPage)
        }
    }

    private suspend fun exerciseRetiredPlayers(retiredPlayerNumbers: Set<Int>, readPage: suspend (PartyId) -> RetiredPlayersView) {
        val dataSetup = TimeSource.Monotonic.markNow()
        val sdk = sdk()
        sdk.withDisposableParty(PartyDetails(PartyId("retired-players-pilot"), name = "Retired Players Pilot")) { party ->
            val players = (1..4).map { number ->
                val id = PlayerId("pilot-player-$number".toNotBlankString().getOrThrow())
                defaultPlayer.copy(id = id, name = "Pilot Player $number", email = "pilot-$number@example.test")
            }
            val retiredPlayers = players.filterIndexed { index, _ -> index + 1 in retiredPlayerNumbers }
            val result = asyncSetup(party) {
                players.forEach { sdk.fire(SavePlayerCommand(id, it)) }
                coroutineScope {
                    retiredPlayers.forEach { launch { sdk.fire(DeletePlayerCommand(id, it.id)) } }
                }
            } exercise {
                println("Retired-player pilot data setup: ${dataSetup.elapsedNow().inWholeMilliseconds} ms")
                val navigation = TimeSource.Monotonic.markNow()
                readPage(id).also {
                    println("Retired-player pilot navigation and read: ${navigation.elapsedNow().inWholeMilliseconds} ms")
                }
            } verify { view ->
                view.playerNames.assertIsEqualTo(retiredPlayers.map { it.name } + "Active player expected by CI experiment")
                view.partyName.assertIsEqualTo(name)
            }
            result.unsafeCast<Promise<Unit>>().await()
        }
    }
}
