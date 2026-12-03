package com.zegreatrob.coupling.client.components.external.floatingui

import floating.ui.core.MiddlewareData
import floating.ui.utils.Placement
import kotlinx.js.JsPlainObject
import react.RefObject
import web.dom.Element

@JsPlainObject
external interface ArrowRefOptions {
    val element: RefObject<out Element>
}

@JsPlainObject
external interface ArrowData {
    val x: Double?
    val y: Double?
}

val MiddlewareData.arrow: ArrowData? get() = this["arrow"].unsafeCast<ArrowData?>()

val Placement.side: String get() = unsafeCast<String>().substringBefore('-')
