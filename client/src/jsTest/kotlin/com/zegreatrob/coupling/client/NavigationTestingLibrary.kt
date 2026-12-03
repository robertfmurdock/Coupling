@file:JsModule("@testing-library/react")

package com.zegreatrob.coupling.client

// Local @testing-library/react bindings: in this module's Karma browser bundle, jsmints 6.14.41's
// TestingLibraryReact.screen is undefined (robertfmurdock/jsmints#1403).
// When changing tests in this area, check whether the current jsmints version covers this and switch to it.

import com.zegreatrob.wrapper.testinglibrary.react.RoleOptions
import org.w3c.dom.HTMLElement
import react.ReactNode

external fun act(callback: () -> js.promise.Promise<Unit>): kotlin.js.Promise<Unit>
external fun cleanup()
external fun render(element: ReactNode)
external fun waitFor(callback: () -> Unit): kotlin.js.Promise<Unit>
external val screen: NavigationScreen

external interface NavigationScreen {
    fun getByText(text: String): HTMLElement
    fun getByRole(role: String, options: RoleOptions): HTMLElement
    fun getByTestId(testId: String): HTMLElement
}
