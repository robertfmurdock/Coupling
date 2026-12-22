package com.zegreatrob.coupling.client.pairassignments

import com.zegreatrob.coupling.client.components.player.PlayerCard
import com.zegreatrob.coupling.model.pairassignmentdocument.pairOf
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer
import react.FC
import react.PropsWithChildren
import react.create
import react.dom.html.ReactHTML.button
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.img
import react.useMemo
import react.useState
import web.cssom.ClassName

internal fun loadingDancers(
    rob: String,
    autumn: String,
) = pairOf(
    defaultPlayer.copy(id = PlayerId.new(), name = "rob", imageURL = rob),
    defaultPlayer.copy(id = PlayerId.new(), name = "autumn", imageURL = autumn),
)

external interface AccessDanceProps : PropsWithChildren {
    var loading: Boolean
    var still: Boolean
    var rob: String
    var autumn: String
}

internal val AccessDance = FC<AccessDanceProps> { props ->
    var paused by useState(false)
    val phase = when {
        props.loading -> "loading"
        paused -> "paused"
        else -> "failed"
    }
    div {
        className = ClassName("party-access $phase" + if (props.still) " still" else "")
        PartyDancers {
            loading = props.loading
            rob = props.rob
            autumn = props.autumn
        }
        +props.children
        if (!props.loading && !props.still) {
            button {
                onClick = { paused = !paused }
                +if (paused) "Resume motion" else "Pause motion"
            }
        }
    }
}

private val PartyDancers = FC<AccessDanceProps> { props ->
    var turns by useState(0)
    val dancers = useMemo(props.rob, props.autumn) { loadingDancers(props.rob, props.autumn) }
    div {
        className = ClassName(if (props.loading || turns < 3) "party-dancers turning" else "party-dancers")
        ariaHidden = true
        dancers.forEachIndexed { index, player ->
            div {
                className = ClassName(player.name)
                if (index == 0) {
                    onAnimationIteration = {
                        if (it.animationName == "party-turn" && !props.loading) turns++
                    }
                }
                PlayerCard(
                    player = player,
                    size = 50,
                    portrait = img.create {
                        alt = ""
                        src = player.imageURL
                        width = 50.0
                        height = 50.0
                    },
                )
            }
        }
    }
}
