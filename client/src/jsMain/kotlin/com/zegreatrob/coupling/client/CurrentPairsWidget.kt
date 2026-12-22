package com.zegreatrob.coupling.client

import com.zegreatrob.coupling.client.components.CouplingImages
import com.zegreatrob.coupling.client.components.pairassignments.assignedPairCards
import com.zegreatrob.coupling.client.components.pairassignments.currentPlayers
import com.zegreatrob.coupling.client.components.player.PlayerCard
import com.zegreatrob.coupling.client.demo.LoadingScreen
import com.zegreatrob.coupling.client.pairassignments.AccessDance
import com.zegreatrob.coupling.model.pairassignmentdocument.toCouplingPair
import com.zegreatrob.coupling.model.pairassignmentdocument.withPins
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer
import kotools.types.text.toNotBlankString
import react.Fragment
import react.Key
import react.create
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.img

private external interface WidgetPlayer {
    val id: String
    val name: String
    val imageURL: String?
}

private external interface WidgetGroup {
    val players: Array<WidgetPlayer>
}

private fun WidgetPlayer.toPlayer() = defaultPlayer.copy(
    id = PlayerId(id.toNotBlankString().getOrThrow()),
    name = name,
    imageURL = imageURL?.let { avatarPath.find(it)?.value },
)

private val avatarPath = Regex("""^https://avatars\.githubusercontent\.com/u/\d+(?=\?|$)""")

@JsExport
fun loadingPairs(rob: String, autumn: String, overlay: String): dynamic {
    CouplingImages.images = CouplingImages.images.copy(robPng = rob, autumnPng = autumn, overlayPng = overlay)
    return LoadingScreen.create()
}

@JsExport
fun currentPairsCards(party: dynamic): dynamic {
    val current = currentPlayers(party.playerList.unsafeCast<Array<WidgetPlayer>>().map { it.toPlayer() })
    val groups = party.currentPairingSet?.pairs.unsafeCast<Array<WidgetGroup>?>()
    if (groups.isNullOrEmpty()) return "No current pairs"
    return Fragment.create {
        groups.forEach { group ->
            val pair = group.players.map { current(it.toPlayer()) }.toCouplingPair().withPins()
            assignedPairCards(pair) { (player), tilt ->
                PlayerCard(player, size = 68, tilt = tilt, portrait = portrait(player))
            }
        }
    }
}

@JsExport
fun pairsUnavailable(robImage: String, autumnImage: String): dynamic = AccessDance.create {
    rob = robImage
    autumn = autumnImage
}

private fun portrait(player: Player) = div.create {
    asDynamic()["data-initial"] = player.name.take(1)
    player.imageURL?.let { url ->
        img {
            key = Key(url)
            alt = ""
            src = url
            asDynamic().hidden = true
            onLoad = { it.currentTarget.asDynamic().hidden = false }
        }
    }
}
