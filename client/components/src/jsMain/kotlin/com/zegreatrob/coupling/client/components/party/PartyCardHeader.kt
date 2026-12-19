package com.zegreatrob.coupling.client.components.party

import com.zegreatrob.coupling.client.components.CardHeader
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import emotion.react.css
import react.Props
import web.cssom.constants.none
import web.cssom.globals.inherit
import web.cssom.invoke

external interface PartyCardHeaderProps : Props {
    var party: PartyDetails
    var size: Int
}

@ReactFunc
val PartyCardHeader by nfc<PartyCardHeaderProps> { (party, size) ->
    CardHeader {
        this.size = size
        css {
            "a" {
                color = inherit
                textDecoration = none
            }
        }
        this.headerContent = party.name ?: ""
    }
}
