package com.zegreatrob.coupling.client.components.stats

import emotion.react.css
import react.FC
import react.PropsWithChildren
import react.dom.html.ReactHTML.div
import web.cssom.AlignItems
import web.cssom.Display
import web.cssom.FontSize
import web.cssom.baseline
import web.cssom.fr
import web.cssom.grid
import web.cssom.invoke
import web.cssom.px
import web.cssom.smaller

external interface ContributionControlPanelFrameProps : PropsWithChildren {
    var stackAtNarrowWidths: Boolean?
}

val ContributionControlPanelFrame = FC<ContributionControlPanelFrameProps> { props ->
    div {
        css {
            margin = 6.px
            display = Display.grid
            fontSize = FontSize.smaller
            gridTemplateColumns = web.cssom.functions.repeat(2, 1.fr)
            alignItems = AlignItems.baseline
            if (props.stackAtNarrowWidths == true) {
                "@media (max-width: 600px)" {
                    gridTemplateColumns = web.cssom.functions.repeat(1, 1.fr)
                }
            }
        }
        +props.children
    }
}
