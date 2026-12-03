@file:JsModule("@testing-library/user-event")

package com.zegreatrob.coupling.client

// Local user-event bindings: jsmints 6.14.41's UserEvent lacks tab, keyboard, hover and unhover
// (robertfmurdock/jsmints#1403).
// When changing tests in this area, check whether the current jsmints version covers this and switch to it.

import org.w3c.dom.HTMLElement
import kotlin.js.Promise

external val userEvent: KeyboardUserEventFactory

external interface KeyboardUserEventFactory {
    fun setup(): KeyboardUserEvent
}

external interface KeyboardUserEvent {
    fun click(element: HTMLElement): Promise<Unit>
    fun hover(element: HTMLElement): Promise<Unit>
    fun unhover(element: HTMLElement): Promise<Unit>
    fun tab(): Promise<Unit>
    fun keyboard(text: String): Promise<Unit>
}
