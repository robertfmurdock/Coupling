@file:JsModule("@floating-ui/react-dom")

package com.zegreatrob.coupling.client.components.external.floatingui

import floating.ui.dom.Middleware

// Stand-ins for gaps in kotlin-floating-ui-react-dom (Wrappers BOM 2026.11.5): no flip binding,
// ShiftOptions requires every option, and ArrowOptions omits the React ref form of `element`.
// When changing code in this area, check whether the current wrapper version covers this and switch to it.
external fun flip(): Middleware

external fun shift(): Middleware

external fun arrow(options: ArrowRefOptions): Middleware
