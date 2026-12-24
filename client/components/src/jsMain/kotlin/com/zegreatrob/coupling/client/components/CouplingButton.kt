package com.zegreatrob.coupling.client.components

import emotion.css.ClassName
import emotion.css.cx
import emotion.serialize.CSSObject
import js.objects.Object
import js.objects.unsafeJso
import react.FC
import react.PropsWithChildren
import react.PropsWithClassName
import react.dom.html.ButtonHTMLAttributes
import react.dom.html.ReactHTML
import react.unaryPlus
import web.cssom.`&:disabled`
import web.cssom.`&:hover`
import web.cssom.`&:visited`
import web.cssom.AlignItems
import web.cssom.AnimationPlayState
import web.cssom.BackgroundRepeat
import web.cssom.Border
import web.cssom.BoxShadow
import web.cssom.Color
import web.cssom.Cursor
import web.cssom.Display
import web.cssom.FontWeight
import web.cssom.LineStyle
import web.cssom.Margin
import web.cssom.Padding
import web.cssom.Position
import web.cssom.TextShadow
import web.cssom.VerticalAlign
import web.cssom.bold
import web.cssom.center
import web.cssom.color.white
import web.cssom.constants.none
import web.cssom.functions.rgb
import web.cssom.functions.url
import web.cssom.inlineFlex
import web.cssom.invoke
import web.cssom.middle
import web.cssom.number
import web.cssom.paused
import web.cssom.pointer
import web.cssom.px
import web.cssom.relative
import web.cssom.repeatX
import web.cssom.solid
import web.html.ButtonType
import web.html.HTMLButtonElement
import web.html.button

val buttonRuleset: CSSObject.() -> Unit = {
    backgroundImage = url(CouplingImages.images.overlayPng)
    backgroundRepeat = BackgroundRepeat.repeatX

    display = Display.inlineFlex
    alignItems = AlignItems.center
    padding = Padding(5.px, 10.px, 6.px)
    color = white
    textDecoration = none
    borderRadius = 6.px
    boxShadow = BoxShadow(offsetX = 0.px, offsetY = 1.px, blurRadius = 3.px, color = rgb(0, 0, 0, 0.6))
    textShadow = TextShadow(0.px, (-1).px, 1.px, rgb(0, 0, 0, 0.25))
    border = Border(1.px, LineStyle.solid, rgb(0, 0, 0, 0.25))
    position = Position.relative
    cursor = Cursor.pointer
    asDynamic()["text-fill-color"] = "initial"
    asDynamic()["text-stroke-width"] = "initial"
    asDynamic()["text-stroke-color"] = "initial"
    margin = 2.px

    "i" {
        margin = Margin(0.px, 5.px, 0.px, 0.px)
    }

    `&:visited` {
        borderBottom = Border(1.px, LineStyle.solid, rgb(0, 0, 0, 0.25))
    }

    `&:disabled` {
        animationPlayState = AnimationPlayState.paused
    }
}

val small: CSSObject = unsafeJso {
    fontSize = 11.px
}
val medium: CSSObject = unsafeJso {
    fontSize = 13.px
    fontWeight = FontWeight.bold
    lineHeight = number(1.0)
}
val large: CSSObject = unsafeJso {
    fontSize = 14.px
    padding = Padding(8.px, 14.px, 9.px)
}
val supersize: CSSObject = unsafeJso {
    fontSize = 34.px
    padding = Padding(8.px, 14.px, 9.px)
}
val pink: CSSObject = unsafeJso {
    backgroundColor = Color("#e22092")
    `&:hover` {
        backgroundColor = Color("#c81e82")
    }
    `&:disabled` {
        backgroundColor = Color("#c81e82")
    }
}
val lightGreen: CSSObject = unsafeJso {
    backgroundColor = Color("#7fd8be")
    color = Color("#3e474c")
    textShadow = none
    `&:hover` {
        backgroundColor = Color("#68b39d")
    }
}
val green: CSSObject = unsafeJso {
    backgroundColor = Color("#42805e")
    `&:hover` {
        backgroundColor = Color("#29533d")
    }
}
val red: CSSObject = unsafeJso {
    backgroundColor = Color("#e62727")
    `&:hover` {
        backgroundColor = Color("#cf2525")
    }
}
val orange: CSSObject = unsafeJso {
    backgroundColor = Color("#ff5c00")
    `&:hover` {
        backgroundColor = Color("#d45500")
    }
}
val blue: CSSObject = unsafeJso {
    backgroundColor = Color("#345995")
    `&:hover` {
        backgroundColor = Color("#5188e1")
    }
}
val white: CSSObject = unsafeJso {
    buttonColors(
        backgroundColor = Color("#f3ffff"),
        color = Color("#3e474c"),
    )
    textShadow = none
    ":hover" {
        backgroundColor = Color("#cdd7d7")
    }
}
val yellow: CSSObject = unsafeJso {
    buttonColors(
        backgroundColor = Color("#eac435"),
        color = Color("#3e474c"),
    )
    textShadow = none
    ":hover" {
        backgroundColor = Color("#cbaa2d")
    }
}

private fun CSSObject.buttonColors(backgroundColor: Color, color: Color) {
    this.backgroundColor = backgroundColor
    this.color = color
}

val black: CSSObject = unsafeJso {
    backgroundColor = Color("#222222")
    ":hover" {
        backgroundColor = Color("#333")
    }
}

external interface CouplingButtonProps :
    PropsWithChildren,
    PropsWithClassName {
    var sizeRuleSet: CSSObject?
    var colorRuleSet: CSSObject?
    var onClick: (() -> Unit)?
    var buttonProps: ButtonHTMLAttributes<HTMLButtonElement>?
}

val CouplingButton = FC<CouplingButtonProps> { props ->
    val sizeRuleSet = props.sizeRuleSet ?: medium
    val colorRuleSet = props.colorRuleSet ?: black
    val onClick = props.onClick ?: {}

    ReactHTML.button {
        type = ButtonType.button
        +props.buttonProps
        this.onClick = { onClick() }
        className = cx(
            this.className,
            ClassName {
                "*" { verticalAlign = VerticalAlign.middle }
                buttonRuleset()
                Object.assign(this, sizeRuleSet, colorRuleSet)
            },
            props.className,
        )
        +props.children
    }
}
