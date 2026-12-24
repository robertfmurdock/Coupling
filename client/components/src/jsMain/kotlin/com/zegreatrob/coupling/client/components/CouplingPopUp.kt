package com.zegreatrob.coupling.client.components

import com.zegreatrob.coupling.client.components.external.floatingui.ArrowRefOptions
import com.zegreatrob.coupling.client.components.external.floatingui.arrow
import com.zegreatrob.coupling.client.components.external.floatingui.flip
import com.zegreatrob.coupling.client.components.external.floatingui.shift
import com.zegreatrob.coupling.client.components.external.floatingui.side
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import emotion.react.css
import floating.ui.dom.autoUpdate
import floating.ui.react.dom.UseFloatingOptions
import floating.ui.react.dom.UseFloatingReturn
import floating.ui.react.dom.offset
import floating.ui.react.dom.useFloating
import floating.ui.utils.Placement
import floating.ui.utils.Side
import floating.ui.utils.Strategy
import react.PropsWithChildren
import react.RefObject
import react.dom.html.ReactHTML.div
import react.useRef
import web.cssom.`&::before`
import web.cssom.Color
import web.cssom.Display
import web.cssom.FontWeight
import web.cssom.Padding
import web.cssom.Position
import web.cssom.Visibility
import web.cssom.absolute
import web.cssom.bold
import web.cssom.color.white
import web.cssom.constants.none
import web.cssom.deg
import web.cssom.functions.rotate
import web.cssom.globals.inherit
import web.cssom.hidden
import web.cssom.inlineBlock
import web.cssom.integer
import web.cssom.invoke
import web.cssom.px
import web.cssom.string
import web.cssom.visible
import web.dom.Element
import web.html.HTMLElement

class CouplingPopUpPosition(
    val floating: UseFloatingReturn<Element>,
    val arrowRef: RefObject<HTMLElement>,
)

fun useCouplingPopUpPosition(reference: Element?, placement: Placement): CouplingPopUpPosition {
    val arrowRef = useRef<HTMLElement>()
    val floating = useFloating(
        UseFloatingOptions(
            placement = placement,
            strategy = Strategy.absolute,
            middleware = arrayOf(offset(10.0), flip(), shift(), arrow(ArrowRefOptions(element = arrowRef))),
            whileElementsMounted = { reference, floating, update -> autoUpdate(reference, floating, update) },
            elements = UseFloatingOptions.Elements(reference = reference),
        ),
    )
    return CouplingPopUpPosition(floating, arrowRef)
}

external interface CouplingPopUpProps : PropsWithChildren {
    var hide: Boolean
    var popUpPosition: CouplingPopUpPosition
}

@ReactFunc
val CouplingPopUp by nfc<CouplingPopUpProps> { props ->
    val floating = props.popUpPosition.floating
    val arrowData = floating.middlewareData.arrow
    div {
        css {
            if (props.hide) display = none
        }
        div {
            css {
                background = Color("#333333eb")
                color = white
                fontWeight = FontWeight.bold
                padding = Padding(4.px, 8.px)
                borderRadius = 20.px
                zIndex = integer(200)
                display = Display.inlineBlock
            }
            ref = floating.refs.setFloating
            style = floating.floatingStyles

            +props.children

            div {
                css {
                    visibility = Visibility.hidden
                    position = Position.absolute
                    width = 8.px
                    height = 8.px
                    background = inherit
                    when (floating.placement.side) {
                        Side.top -> bottom = (-4).px
                        Side.bottom -> top = (-4).px
                        Side.left -> right = (-4).px
                        Side.right -> left = (-4).px
                    }
                    arrowData?.x?.let { left = it.px }
                    arrowData?.y?.let { top = it.px }
                    `&::before` {
                        position = Position.absolute
                        width = 8.px
                        height = 8.px
                        background = inherit
                        visibility = Visibility.visible
                        content = string("''")
                        transform = rotate(45.deg)
                        top = 0.px
                        left = 0.px
                    }
                }
                ref = props.popUpPosition.arrowRef
                asDynamic()["data-testid"] = "coupling-pop-up-arrow"
            }
        }
    }
}
