package com.zegreatrob.coupling.client.components

import com.zegreatrob.coupling.client.components.external.fitty.fitty
import com.zegreatrob.minreact.nfc
import emotion.react.css
import kotlinx.coroutines.DelicateCoroutinesApi
import react.PropsWithClassName
import react.dom.html.ReactHTML.div
import react.useLayoutEffectOnce
import react.useRef
import web.cssom.AlignItems
import web.cssom.BackgroundRepeat
import web.cssom.Color
import web.cssom.Display
import web.cssom.FlexDirection
import web.cssom.FontWeight
import web.cssom.LineStyle
import web.cssom.Margin
import web.cssom.Overflow
import web.cssom.Position
import web.cssom.VerticalAlign
import web.cssom.absolute
import web.cssom.bold
import web.cssom.center
import web.cssom.column
import web.cssom.deg
import web.cssom.em
import web.cssom.flex
import web.cssom.functions.rgb
import web.cssom.functions.rotatex
import web.cssom.functions.scale
import web.cssom.functions.url
import web.cssom.hidden
import web.cssom.integer
import web.cssom.px
import web.cssom.relative
import web.cssom.repeatX
import web.cssom.top
import web.cssom.visible
import web.html.HTMLDivElement

external interface CardHeaderProps : PropsWithClassName {
    var size: Int
    var headerContent: String
}

@OptIn(DelicateCoroutinesApi::class)
val CardHeader by nfc<CardHeaderProps> { props ->
    val size = props.size
    val headerContainerRef = useRef<HTMLDivElement>(null)
    useLayoutEffectOnce {
        headerContainerRef.current?.fitContent(size)
    }
    div {
        css(props.className) {
            margin = Margin((size * 0.02).px, 0.px)
            height = (size * 0.33).px
            verticalAlign = VerticalAlign.top
            overflow = Overflow.visible
            display = Display.flex
            alignItems = AlignItems.center
            flexDirection = FlexDirection.column
            position = Position.relative
            transform = scale(1.1)
            perspective = 10.em
        }
        div {
            css {
                position = Position.absolute
                overflow = Overflow.hidden
                borderRadius = (size / 10).px
                top = 0.px
                left = 0.px
                right = 0.px
                bottom = 0.px
                transform = rotatex(20.deg)
                backgroundColor = rgb(255, 255, 255, 0.4)
                backgroundImage = url(CouplingImages.images.overlayPng)
                backgroundRepeat = BackgroundRepeat.repeatX
                borderStyle = LineStyle.hidden
                borderColor = Color("#00000054")
                borderWidth = 1.px
                fontWeight = FontWeight.bold
            }
        }
        div {
            css {
                height = (size * 0.33).px
                zIndex = integer(100)
            }
            ref = headerContainerRef
            div {
                asDynamic()["data-card-label"] = ""
                css {
                    display = Display.flex
                    alignItems = AlignItems.center
                    height = (size * 0.33).px
                }
                +props.headerContent.ifBlank { "Unknown" }
            }
        }
    }
}

private fun HTMLDivElement.fitContent(size: Int): Unit = fitty(
    maxFontHeight = (size * 0.3),
    minFontHeight = (size * 0.10),
    multiLine = true,
)
