package com.zegreatrob.coupling.client

import com.zegreatrob.coupling.client.components.pairassignments.currentPlayers
import com.zegreatrob.coupling.client.gql.DashboardPairsQuery
import com.zegreatrob.coupling.model.pairassignmentdocument.CouplingPair
import com.zegreatrob.coupling.model.pairassignmentdocument.toCouplingPair
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer

internal fun DashboardPairsQuery.Party.currentGroups(): List<CouplingPair> {
    val current = currentPlayers(playerList.map { widgetPlayer(it.id, it.name, it.imageURL) })
    return currentPairingSet?.pairs.orEmpty().map { group ->
        group.players.map { current(widgetPlayer(it.id, it.name, it.imageURL)) }.toCouplingPair()
    }
}

private val avatarPath = Regex("""^https://avatars\.githubusercontent\.com/u/\d+(?=\?|$)""")

private fun widgetPlayer(id: PlayerId, name: String, imageURL: String?) = defaultPlayer.copy(
    id = id,
    name = name,
    imageURL = imageURL?.let { avatarPath.find(it)?.value },
)
