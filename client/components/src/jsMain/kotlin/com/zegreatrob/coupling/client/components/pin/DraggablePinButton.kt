package com.zegreatrob.coupling.client.components.pin

import com.zegreatrob.coupling.client.components.external.reactdnd.useDrag
import com.zegreatrob.coupling.client.components.pairassignments.suppressClickAfterDrag
import com.zegreatrob.coupling.model.pin.Pin
import com.zegreatrob.coupling.model.pin.PinId
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import emotion.react.css
import kotools.types.text.toNotBlankString
import react.Props
import react.ReactNode
import react.dom.html.ReactHTML
import react.useRef
import web.cssom.AnimationIterationCount
import web.cssom.Display
import web.cssom.TransitionProperty
import web.cssom.TransitionTimingFunction
import web.cssom.all
import web.cssom.easeIn
import web.cssom.ident
import web.cssom.infinite
import web.cssom.inlineBlock
import web.cssom.s
import web.html.HTMLElement
import kotlin.js.Json

const val PIN_DRAG_ITEM_TYPE = "PAIR_PIN"

external interface DraggablePinButtonProps : Props {
    var pin: Pin
    var scale: PinButtonScale
    var endCallback: (pinId: PinId, dropResult: Json?) -> Unit
    var assignmentAction: ReactNode?
    var onDragStarted: (() -> Unit)?
}

@ReactFunc
val DraggablePinButton by nfc<DraggablePinButtonProps> { props ->
    val pin = props.pin
    val scale = props.scale
    val (_, drag) = useDrag<Unit>(
        itemType = PIN_DRAG_ITEM_TYPE,
        itemId = pin.id.value.toString(),
        endCallback = { itemId, dropResult ->
            props.endCallback(
                PinId(itemId.toNotBlankString().getOrThrow()),
                dropResult,
            )
        },
    )
    val draggableRef = useRef<HTMLElement>(null)
    val dragged = useRef(false)

    drag(draggableRef)

    ReactHTML.span {
        ref = draggableRef
        props.onDragStarted?.let { suppressClickAfterDrag(dragged, it) }
        css {
            display = Display.inlineBlock
            transitionDuration = 0.4.s
            transitionProperty = TransitionProperty.all
            transitionTimingFunction = TransitionTimingFunction.easeIn
            animationDuration = 0.25.s
            animationName = ident("pulsate")
            animationIterationCount = AnimationIterationCount.infinite
        }
        PinButton(pin = pin, scale = scale, showTooltip = true, assignmentAction = props.assignmentAction)
    }
}
