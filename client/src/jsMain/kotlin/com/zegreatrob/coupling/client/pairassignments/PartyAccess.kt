package com.zegreatrob.coupling.client.pairassignments

import com.zegreatrob.coupling.client.components.CouplingImages
import com.zegreatrob.coupling.client.components.CouplingLink
import com.zegreatrob.coupling.client.components.large
import com.zegreatrob.coupling.client.components.useAnimationsDisabled
import com.zegreatrob.coupling.client.components.yellow
import react.ChildrenBuilder
import react.FC
import react.Props
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.h1
import react.dom.html.ReactHTML.p
import react.dom.html.ReactHTML.progress
import web.aria.AriaRole
import web.cssom.ClassName

external interface PartyAccessProps : Props {
    var loading: Boolean
}

internal val PartyAccess = FC<PartyAccessProps> { props ->
    val disabled = useAnimationsDisabled()
    AccessDance {
        loading = props.loading
        still = disabled
        rob = CouplingImages.images.robPng
        autumn = CouplingImages.images.autumnPng
        if (props.loading) progress { ariaLabel = "Loading page" } else partyRecovery()
    }
}

internal val PartyRecovery = FC {
    div {
        className = ClassName("party-access")
        partyRecovery()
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
