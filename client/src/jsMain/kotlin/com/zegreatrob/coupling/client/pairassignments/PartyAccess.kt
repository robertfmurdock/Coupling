package com.zegreatrob.coupling.client.pairassignments

import com.zegreatrob.coupling.client.components.CouplingLink
import com.zegreatrob.coupling.client.components.large
import com.zegreatrob.coupling.client.components.yellow
import react.FC
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.h1
import react.dom.html.ReactHTML.p
import web.aria.AriaRole
import web.cssom.ClassName

internal val PartyRecovery = FC {
    div {
        className = ClassName("party-access")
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
}
