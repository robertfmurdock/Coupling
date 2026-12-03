@file:JsModule("@floating-ui/react-dom")

package com.zegreatrob.coupling.client.components.external.floatingui

import floating.ui.dom.Middleware

// The Kotlin wrapper has no flip binding, and its ShiftOptions makes every option required.
external fun flip(): Middleware

external fun shift(): Middleware
