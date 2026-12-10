package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.player.DeletePlayerCommand
import com.zegreatrob.coupling.action.player.SavePlayerCommand
import com.zegreatrob.coupling.action.player.fire
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer
import com.zegreatrob.coupling.sdk.CouplingSdkDispatcher
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.action.ActionCannon
import com.zegreatrob.testmints.async.asyncTestTemplate
import kotlinx.coroutines.await
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotools.types.text.toNotBlankString
import kotlin.test.Test

internal data class RetiredPlayersView(val playerNames: List<String>, val partyName: String)

internal class RetiredPlayersContext(
    private val sdk: ActionCannon<CouplingSdkDispatcher>,
    val party: PartyDetails,
    val readPage: suspend (PartyId) -> RetiredPlayersView,
) {
    private val players = (1..4).map { number ->
        defaultPlayer.copy(
            id = PlayerId("player-$number".toNotBlankString().getOrThrow()),
            name = "Player $number",
            email = "player-$number@example.test",
        )
    }

    suspend fun savePlayersRetiring(vararg names: String) {
        players.forEach { sdk.fire(SavePlayerCommand(party.id, it)) }
        coroutineScope {
            players.filter { it.name in names }.forEach { launch { sdk.fire(DeletePlayerCommand(party.id, it.id)) } }
        }
    }
}

class RetiredPlayersPageE2ETest {
    private val retirementPartyOfFourPlayers = asyncTestTemplate<suspend (PartyId) -> RetiredPlayersView> { test ->
        readRetiredPlayers { readPage -> test(readPage) }.await()
    }.extend<RetiredPlayersContext> { readPage, test ->
        val sdk = sdk()
        sdk.withDisposableParty(PartyDetails(PartyId("retired-players"), name = "Retirement Party")) { party ->
            test(RetiredPlayersContext(sdk, party, readPage))
        }
    }

    @Test
    fun showsTheRetiredPlayers() = retirementPartyOfFourPlayers {
        savePlayersRetiring("Player 1", "Player 2", "Player 4")
    } exercise {
        readPage(party.id)
    } verify { view ->
        view.assertIsEqualTo(
            RetiredPlayersView(playerNames = listOf("Player 1", "Player 2", "Player 4"), partyName = "Retirement Party"),
        )
    }

    @Test
    fun showsNoCardsWhenNoPlayersAreRetired() = retirementPartyOfFourPlayers {
        savePlayersRetiring()
    } exercise {
        readPage(party.id)
    } verify { view ->
        view.assertIsEqualTo(RetiredPlayersView(playerNames = emptyList(), partyName = "Retirement Party"))
    }
}
