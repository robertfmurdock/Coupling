package com.zegreatrob.coupling.client.components.pairassignments

import com.zegreatrob.coupling.action.pairassignmentdocument.DeletePairAssignmentsCommand
import com.zegreatrob.coupling.client.components.Controls
import com.zegreatrob.coupling.client.components.ServerMessage
import com.zegreatrob.coupling.client.components.external.reactdnd.dndProvider
import com.zegreatrob.coupling.client.components.external.reactdndhtml5backend.html5Backend
import com.zegreatrob.coupling.client.components.party.PartyBrowser
import com.zegreatrob.coupling.client.components.player.PlayerRoster
import com.zegreatrob.coupling.model.Boost
import com.zegreatrob.coupling.model.CouplingSocketMessage
import com.zegreatrob.coupling.model.flatMap
import com.zegreatrob.coupling.model.map
import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSet
import com.zegreatrob.coupling.model.pairassignmentdocument.PinnedCouplingPair
import com.zegreatrob.coupling.model.pairassignmentdocument.players
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import emotion.css.ClassName
import emotion.serialize.CSSObject
import react.Key
import react.Props
import react.dom.html.ReactHTML.div
import react.useEffect
import web.cssom.Color
import web.cssom.Display
import web.cssom.LineStyle
import web.cssom.Padding
import web.cssom.px
import web.cssom.vh

val pairAssignmentsClassName = ClassName { pairAssignmentStyles() }

external interface PairAssignmentsProps : Props {
    var party: PartyDetails
    var boost: Boost?
    var players: List<Player>
    var pairs: PairingSet?
    var setPairs: (PairingSet) -> Unit
    var controls: Controls<DeletePairAssignmentsCommand.Dispatcher>
    var message: CouplingSocketMessage
    var allowSave: Boolean
    var onReady: (() -> Unit)?
}

@ReactFunc
val PairAssignments by nfc<PairAssignmentsProps> { props ->
    val (party, boost, players, pairs, setPairs, controls, message, allowSave) = props
    val onReady = props.onReady
    useEffect(onReady) { onReady?.invoke() }

    val pairAssignments = pairs?.overlayUpdatedPlayers(players)
    val notPairedPlayers = notPairedPlayers(players, pairs)
    dndProvider {
        backend = html5Backend
        div {
            className = pairAssignmentsClassName
            div {
                PartyBrowser(party, boost)
                PairSection(party, players, pairAssignments, allowSave, setPairs, controls) {
                    ControlPanel(party)
                }
            }
            PlayerRoster(label = "Unpaired players", partyId = party.id, players = notPairedPlayers)
            ServerMessage(message, key = Key("${message.text} ${message.players.size}"))
        }
    }
}

private fun CSSObject.pairAssignmentStyles() {
    display = Display.inlineBlock
    minHeight = 100.vh
    padding = Padding(0.px, 25.px, 25.px, 25.px)
    borderStyle = LineStyle.solid
    borderTopWidth = 2.px
    borderBottomWidth = 2.px
    borderLeftWidth = 12.px
    borderRightWidth = 12.px
    borderRadius = 82.px
    borderColor = Color("#ff8c00")
    backgroundColor = Color("#faf0d2")
}

private fun PairingSet.overlayUpdatedPlayers(players: List<Player>) = copy(
    pairs = pairs.map { pair ->
        pair.copy(
            pinnedPlayers = pair.pinnedPlayers.map { pinnedPlayer ->
                pinnedPlayer.copy(
                    player = players.firstOrNull { p -> p.id == pinnedPlayer.player.id }
                        ?: pinnedPlayer.player,
                )
            },
        )
    },
)

private fun notPairedPlayers(players: List<Player>, pairAssignments: PairingSet?) = if (pairAssignments == null) {
    players
} else {
    val currentlyPairedPlayerIds = pairAssignments.currentlyPairedPlayerIds()
    players.filterNot { player -> currentlyPairedPlayerIds.contains(player.id) }
}

private fun PairingSet.currentlyPairedPlayerIds() = pairs.flatMap(PinnedCouplingPair::players)
    .map(Player::id)
