package com.zegreatrob.coupling.client.components.pairassignments

import com.zegreatrob.coupling.model.map
import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSet
import com.zegreatrob.coupling.model.player.Player

fun PairingSet.overlayUpdatedPlayers(roster: List<Player>): PairingSet {
    // Preserve the page’s first match if a roster repeats an ID.
    val byId = roster.asReversed().associateBy(Player::id)
    return copy(
        pairs = pairs.map { pair ->
            pair.copy(
                pinnedPlayers = pair.pinnedPlayers.map { it.copy(player = byId[it.player.id] ?: it.player) },
            )
        },
    )
}
