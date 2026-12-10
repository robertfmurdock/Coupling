package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.model.party.PartyId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.promise

internal fun readRetiredPlayers(
    test: suspend (suspend (PartyId) -> RetiredPlayersView) -> Unit,
) = CoroutineScope(Dispatchers.Default).promise {
    withSignedInE2eTest {
        test { partyId ->
            RetiredPlayersPage.goTo(partyId)
            RetiredPlayersView(PlayerCard.playerElements.map { it.text() }.toList(), PartyCard.element.text())
        }
    }
}
