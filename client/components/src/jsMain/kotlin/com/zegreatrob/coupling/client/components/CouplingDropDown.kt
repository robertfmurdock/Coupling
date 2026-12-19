package com.zegreatrob.coupling.client.components

import emotion.react.css
import js.objects.Object
import react.FC
import react.PropsWithChildren
import react.dom.html.ReactHTML
import web.cssom.Padding
import web.cssom.Position
import web.cssom.absolute
import web.cssom.em
import web.cssom.px

val CouplingDropDown = FC<PropsWithChildren> { props ->
    ReactHTML.div {
        css {
            fontSize = 14.px
            position = Position.absolute
            Object.assign(this, black)
            padding = Padding(0.2.em, 0.5.em, 0.5.em)
            borderRadius = 1.em
        }
        +props.children
    }
}
