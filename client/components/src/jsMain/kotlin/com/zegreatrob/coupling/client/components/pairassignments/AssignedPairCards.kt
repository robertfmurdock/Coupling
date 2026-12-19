package com.zegreatrob.coupling.client.components.pairassignments

import com.zegreatrob.coupling.model.pairassignmentdocument.PinnedCouplingPair
import com.zegreatrob.coupling.model.pairassignmentdocument.PinnedPlayer
import com.zegreatrob.coupling.model.pairassignmentdocument.pairId
import emotion.react.css
import react.ChildrenBuilder
import react.Fragment
import react.Key
import react.RefObject
import react.dom.html.ReactHTML
import react.dom.html.ReactHTML.div
import web.cssom.Angle
import web.cssom.Color
import web.cssom.Display
import web.cssom.FlexDirection
import web.cssom.LineStyle
import web.cssom.Margin
import web.cssom.Position
import web.cssom.absolute
import web.cssom.color.aliceblue
import web.cssom.color.dimgray
import web.cssom.column
import web.cssom.deg
import web.cssom.em
import web.cssom.hidden
import web.cssom.inlineFlex
import web.cssom.number
import web.cssom.px
import web.cssom.relative
import web.cssom.rotatex
import web.html.HTMLElement

val tiltLeft = (-8).deg
val tiltRight = 8.deg

fun ChildrenBuilder.assignedPairCards(
    pair: PinnedCouplingPair,
    groupRef: RefObject<HTMLElement>? = null,
    pinIsOver: Boolean = false,
    header: ChildrenBuilder.() -> Unit = {},
    footer: ChildrenBuilder.() -> Unit = {},
    playerCard: ChildrenBuilder.(PinnedPlayer, Angle) -> Unit,
) {
    ReactHTML.span {
        asDynamic()["data-assigned-pair"] = pair.toPair().pairId
        css {
            padding = 5.px
            display = Display.inlineFlex
            margin = Margin(0.px, 2.px, 0.px, 2.px)
            position = Position.relative
            perspective = 10.em
            flexDirection = FlexDirection.column
        }
        ref = groupRef

        div {
            css {
                position = Position.absolute
                top = 0.px
                left = 0.px
                right = 0.px
                bottom = 0.px
                transform = rotatex(15.deg)
                borderWidth = 3.px
                borderRadius = 40.px
                borderStyle = LineStyle.hidden
                borderColor = dimgray
                margin = 10.px
                backgroundColor = if (pinIsOver) {
                    Color("#cff8ff")
                } else {
                    aliceblue
                }
                flexGrow = number(1.0)
            }
        }
        div { header() }
        div {
            pair.pinnedPlayers.toList().forEachIndexed { index, player ->
                Fragment {
                    key = Key(player.player.id.value.toString())
                    playerCard(player, if (index % 2 == 0) tiltLeft else tiltRight)
                }
            }
        }

        footer()
    }
}
