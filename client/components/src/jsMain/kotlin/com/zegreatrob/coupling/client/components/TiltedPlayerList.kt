package com.zegreatrob.coupling.client.components

import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.minreact.ReactFunc
import react.ChildrenBuilder
import react.FC
import react.Props
import react.ReactNode
import web.cssom.Angle
import web.cssom.deg

external interface TiltedPlayerListProps : Props {
    var playerList: Iterable<Player>
    var children: (Angle, Player) -> ReactNode
}

private const val MAX_TILT_ANGLE = 8

@ReactFunc
val TiltedPlayerList = FC<TiltedPlayerListProps> { props ->
    TiltedCards(props.playerList) { tilt, player -> +props.children(tilt, player) }
}

fun <T> ChildrenBuilder.TiltedCards(items: Iterable<T>, render: ChildrenBuilder.(Angle, T) -> Unit) {
    val lastIndex = items.count() - 1
    items.forEachIndexed { index, item ->
        val tilt = if (lastIndex > 0) MAX_TILT_ANGLE * (2.0 * index / lastIndex - 1) else 0.0
        render(tilt.deg, item)
    }
}
