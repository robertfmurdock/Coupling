@file:JsModule("@floating-ui/react-dom")

package com.zegreatrob.coupling.client.components.external.floatingui

import floating.ui.dom.Middleware

// The Kotlin wrapper has no flip binding, its ShiftOptions requires every option,
// and its ArrowOptions omits the React ref form of `element`.
external fun flip(): Middleware

external fun shift(): Middleware

external fun arrow(options: ArrowRefOptions): Middleware
