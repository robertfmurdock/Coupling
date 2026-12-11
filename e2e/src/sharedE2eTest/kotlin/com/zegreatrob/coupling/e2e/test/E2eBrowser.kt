package com.zegreatrob.coupling.e2e.test

/**
 * The browser operations shared E2E tests use, implemented once per runner. Lookups find exactly one element by role
 * and accessible name when used. [waitForText] uses bounded lookup and visibility waits. [navigateBy] accepts and
 * records every dialog, waiting up to five seconds for the path to change.
 */
internal interface E2eBrowser {
    suspend fun goTo(path: String)
    suspend fun waitForText(text: String)
    fun button(name: String): E2eClickable
    fun link(name: String): E2eClickable
    fun checkbox(name: String): E2eCheckbox
    fun element(selector: String): E2eClickable
    fun textbox(name: String): E2eInput
    fun combobox(name: String): E2eInput
    fun select(name: String): E2eSelect
    suspend fun path(): String
    suspend fun origin(): String
    suspend fun <T> evaluate(script: () -> T): T
    suspend fun navigateBy(action: suspend () -> Unit): Navigation
}

internal interface E2eClickable {
    suspend fun click()
    suspend fun waitForVisible()
}

internal interface E2eInput {
    suspend fun waitForVisible()
    suspend fun fill(value: String)
    suspend fun value(): String
}

internal interface E2eCheckbox : E2eClickable {
    suspend fun checked(): Boolean
}

internal interface E2eSelect {
    suspend fun selectOption(label: String)
    suspend fun selectedLabel(): String
    suspend fun waitForVisible()
    suspend fun isVisible(): Boolean
}

internal data class Navigation(val path: String, val dialogs: List<String>)

internal const val NAVIGATION_TIMEOUT_MILLIS = 5_000
