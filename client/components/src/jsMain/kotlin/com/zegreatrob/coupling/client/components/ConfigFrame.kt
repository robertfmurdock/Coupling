package com.zegreatrob.coupling.client.components

import com.zegreatrob.minreact.nfc
import react.PropsWithChildren
import react.PropsWithClassName
import web.cssom.Color
import web.cssom.color.black

external interface ConfigFrameProps :
    PropsWithClassName,
    PropsWithChildren {
    var borderColor: Color?
    var backgroundColor: Color?
}

val ConfigFrame by nfc<ConfigFrameProps> { props ->
    PageFrame(
        className = props.className,
        borderColor = props.borderColor ?: black,
        backgroundColor = props.backgroundColor ?: Color("hsla(45, 80%, 96%, 1)"),
    ) {
        +props.children
    }
}
