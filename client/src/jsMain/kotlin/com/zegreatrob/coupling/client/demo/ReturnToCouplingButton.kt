package com.zegreatrob.coupling.client.demo

import com.zegreatrob.coupling.client.components.CouplingImages
import com.zegreatrob.coupling.client.components.CouplingLink
import com.zegreatrob.coupling.client.components.pink
import com.zegreatrob.coupling.client.components.supersize
import com.zegreatrob.coupling.client.components.useAnimationsDisabled
import com.zegreatrob.minreact.nfc
import emotion.css.ClassName
import emotion.react.css
import react.Props
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.img
import web.cssom.AlignItems
import web.cssom.Color
import web.cssom.Display
import web.cssom.Gradient
import web.cssom.LinearColorStop
import web.cssom.Position
import web.cssom.absolute
import web.cssom.center
import web.cssom.color.yellow
import web.cssom.flex
import web.cssom.ident
import web.cssom.integer
import web.cssom.number
import web.cssom.px
import web.cssom.relative
import web.cssom.s

val returnToCouplingButton by nfc<Props> {
    val animationsDisabled = useAnimationsDisabled()
    CouplingLink {
        to = "/parties"
        ariaLabel = "Back to Coupling!"
        sizeRuleSet = supersize
        colorRuleSet = pink
        className = ClassName {
            if (!animationsDisabled) {
                animationName = ident("pulsate")
                animationDuration = 0.75.s
                animationIterationCount = number(4.0)
            }
        }
        couplingLogo()
    }
}

private val couplingLogo by nfc<Props> {
    div {
        css {
            display = Display.flex
            alignItems = AlignItems.center
        }
        div {
            css {
                position = Position.relative
                width = 38.px
                height = 36.px
            }
            div {
                css {
                    position = Position.absolute
                    zIndex = integer(10)
                }
                img {
                    src = CouplingImages.images.logoSvg
                    alt = ""
                }
            }
            div {
                css {
                    position = Position.absolute
                    width = 36.px
                    height = 36.px
                    backgroundImage = radialGradient(
                        yellow,
                        Color("#ffff003d"),
                        Color("#e22092"),
                    )
                    borderRadius = 75.px
                }
            }
        }
    }
}

fun radialGradient(vararg stops: LinearColorStop): Gradient = "radial-gradient($stops)".unsafeCast<Gradient>()
