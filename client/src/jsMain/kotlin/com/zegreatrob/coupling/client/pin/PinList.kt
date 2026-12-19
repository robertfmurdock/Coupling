package com.zegreatrob.coupling.client.pin

import com.zegreatrob.coupling.client.components.ConfigHeader
import com.zegreatrob.coupling.client.components.CouplingLink
import com.zegreatrob.coupling.client.components.large
import com.zegreatrob.coupling.client.components.orange
import com.zegreatrob.coupling.client.components.pin.PinCard
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.pin.Pin
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import emotion.react.css
import emotion.serialize.CSSObject
import react.Key
import react.Props
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.h2
import web.cssom.Border
import web.cssom.Color
import web.cssom.Display
import web.cssom.LineStyle
import web.cssom.TextAlign
import web.cssom.color.black
import web.cssom.inlineBlock
import web.cssom.left
import web.cssom.px
import web.cssom.solid
import web.cssom.vh

external interface PinListProps : Props {
    var party: PartyDetails
    var pins: List<Pin>
}

@ReactFunc
val PinList by nfc<PinListProps> { (party, pins) ->
    div {
        css { pinListStyles() }
        ConfigHeader {
            this.party = party
            +"These are your pins."
        }
        h2 { +"There are many like them, but these are yours." }

        if (pins.isEmpty()) {
            +"Of course, you don't have any yet. If you'd like one, click that button below."
        }

        div {
            pins.forEach { PinCard(partyId = party.id, pin = it, shouldLink = true, key = Key(it.id.toString())) }
        }
        div {
            CouplingLink {
                to = "/${party.id.value}/pin/new"
                sizeRuleSet = large
                colorRuleSet = orange
                +"Add a new pin."
            }
        }
    }
}

private fun CSSObject.pinListStyles() {
    display = Display.inlineBlock
    backgroundColor = Color("#FDF9EDFF")
    padding = 25.px
    minHeight = 100.vh
    border = Border(12.px, LineStyle.solid, black)
    borderTop = 2.px
    borderBottom = 2.px
    borderRadius = 82.px
    textAlign = TextAlign.left
}
