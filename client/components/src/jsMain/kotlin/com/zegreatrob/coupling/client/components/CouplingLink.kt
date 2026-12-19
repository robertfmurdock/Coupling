package com.zegreatrob.coupling.client.components

import emotion.css.ClassName
import emotion.css.cx
import emotion.serialize.CSSObject
import js.objects.Object
import react.FC
import react.PropsWithChildren
import react.PropsWithClassName
import react.router.dom.Link
import web.cssom.VerticalAlign
import web.cssom.invoke
import web.cssom.middle

external interface CouplingLinkProps :
    PropsWithChildren,
    PropsWithClassName {
    var to: String
    var sizeRuleSet: CSSObject?
    var colorRuleSet: CSSObject?
    var ariaLabel: String?
}

val CouplingLink = FC<CouplingLinkProps> { props ->
    Link {
        to = props.to
        ariaLabel = props.ariaLabel
        draggable = false
        className = cx(
            ClassName {
                "*" { verticalAlign = VerticalAlign.middle }
                buttonRuleset()
                Object.assign(this, props.sizeRuleSet ?: medium, props.colorRuleSet ?: black)
            },
            props.className,
        )
        +props.children
    }
}
