package com.zegreatrob.coupling.client.pairassignments

import com.zegreatrob.coupling.client.components.CouplingImages
import com.zegreatrob.coupling.client.components.CouplingLink
import com.zegreatrob.coupling.client.components.large
import com.zegreatrob.coupling.client.components.player.PlayerCard
import com.zegreatrob.coupling.client.components.useAnimationsDisabled
import com.zegreatrob.coupling.client.components.yellow
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer
import react.ChildrenBuilder
import react.FC
import react.Props
import react.create
import react.dom.html.ReactHTML.button
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.h1
import react.dom.html.ReactHTML.img
import react.dom.html.ReactHTML.p
import react.dom.html.ReactHTML.progress
import react.useMemo
import react.useState
import web.aria.AriaRole
import web.cssom.ClassName

external interface PartyAccessProps : Props {
    var loading: Boolean
}

internal val PartyAccess = FC<PartyAccessProps> { props ->
    val disabled = useAnimationsDisabled()
    var paused by useState(false)
    val phase = when {
        props.loading -> "loading"
        paused -> "paused"
        else -> "failed"
    }
    div {
        className = ClassName("party-access $phase" + if (disabled) " still" else "")
        if (props.loading) progress { ariaLabel = "Loading page" }
        PartyDancers { loading = props.loading }
        if (!props.loading) {
            partyRecovery()
            if (!disabled) {
                button {
                    onClick = { paused = !paused }
                    +if (paused) "Resume motion" else "Pause motion"
                }
            }
        }
    }
}

private fun ChildrenBuilder.partyRecovery() {
    div {
        role = "alert".unsafeCast<AriaRole>()
        h1 { +"We couldn’t open this party" }
        p { +"Check the link with the person who shared it, or choose another party." }
    }
    CouplingLink {
        to = "/parties/"
        sizeRuleSet = large
        colorRuleSet = yellow
        +"My parties"
    }
}

private val PartyDancers = FC<PartyAccessProps> { props ->
    var turns by useState(0)
    val dancers = useMemo(Unit) {
        val images = CouplingImages.images
        listOf("rob" to images.robPng, "autumn" to images.autumnPng).map { (name, image) ->
            defaultPlayer.copy(id = PlayerId.new(), name = name, imageURL = image)
        }
    }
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
