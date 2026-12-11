package com.zegreatrob.coupling.client.components

import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.displayName

internal data class ParticipantLabel(val name: String, val qualifier: String? = null) {
    val text: String get() = qualifier?.let { "$name ($it)" } ?: name
}

internal fun participantLabels(players: List<Player>): Map<PlayerId, ParticipantLabel> {
    val distinct = players.distinctBy(Player::id)
    val byName = distinct.groupBy(Player::displayName)
    return distinct.associate { player ->
        val sameName = byName.getValue(player.displayName)
        val label = if (sameName.size == 1) {
            ParticipantLabel(player.displayName)
        } else {
            val qualifier = if (player.email.isBlank() || sameName.count { it.email.equals(player.email, ignoreCase = true) } > 1) {
                player.id.value.toString()
            } else {
                player.email
            }
            ParticipantLabel(player.displayName, qualifier)
        }
        player.id to label
    }
}
