package com.zegreatrob.coupling.client.components.external.floatingui

// Typed access the Floating UI wrappers (BOM 2026.11.5) lack: a ref-based arrow element,
// typed arrow MiddlewareData (an untyped record there), and a Placement side.
// When changing code in this area, check whether the current wrapper version covers this and switch to it.

import floating.ui.core.MiddlewareData
import floating.ui.utils.Placement
import floating.ui.utils.Side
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

val Placement.side: Side get() = unsafeCast<String>().substringBefore('-').unsafeCast<Side>()
