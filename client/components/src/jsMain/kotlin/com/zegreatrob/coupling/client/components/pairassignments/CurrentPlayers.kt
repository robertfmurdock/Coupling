package com.zegreatrob.coupling.client.components.pairassignments

import com.zegreatrob.coupling.model.player.Player

fun currentPlayers(roster: List<Player>): (Player) -> Player {
    // Preserve the page’s first match if a roster repeats an ID.
    val byId = roster.asReversed().associateBy(Player::id)
    return { snapshot -> byId[snapshot.id] ?: snapshot }
}
