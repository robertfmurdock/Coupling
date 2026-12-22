package com.zegreatrob.coupling.client.pairassignments

import com.zegreatrob.coupling.client.components.player.PlayerCard
import com.zegreatrob.coupling.model.pairassignmentdocument.pairOf
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer
import react.FC
import react.Props
import react.create
import react.dom.html.ReactHTML.button
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.img
import react.useMemo
import react.useState
import web.aria.AriaRole
import web.cssom.ClassName

internal fun loadingDancers(
    rob: String,
    autumn: String,
) = pairOf(
    defaultPlayer.copy(id = PlayerId.new(), name = "rob", imageURL = rob),
    defaultPlayer.copy(id = PlayerId.new(), name = "autumn", imageURL = autumn),
)

external interface AccessDanceProps : Props {
    var rob: String
    var autumn: String
}

internal val AccessDance = FC<AccessDanceProps> { props ->
    var paused by useState(false)
    var turns by useState(0)
    val dancers = useMemo(props.rob, props.autumn) { loadingDancers(props.rob, props.autumn) }
    div {
        className = ClassName(if (paused) "party-access paused" else "party-access")
        div {
            className = ClassName(if (turns < 3) "party-dancers turning" else "party-dancers")
            ariaHidden = true
            dancers.forEachIndexed { index, player ->
                div {
                    className = ClassName(player.name)
                    if (index == 0) {
                        onAnimationIteration = {
                            if (it.animationName == "party-turn") turns++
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
        div {
            role = "status".unsafeCast<AriaRole>()
            +"Pairs unavailable"
        }
        button {
            onClick = { paused = !paused }
            +if (paused) "Resume motion" else "Pause motion"
        }
    }
}
