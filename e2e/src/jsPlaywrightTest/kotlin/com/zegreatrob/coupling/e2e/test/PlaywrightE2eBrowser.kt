package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.wrapper.playwright.Locator
import com.zegreatrob.wrapper.playwright.Page
import com.zegreatrob.wrapper.playwright.findOne
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.promise
import org.w3c.dom.url.URL
import kotlin.js.Promise
import kotlin.js.json

internal fun withE2eBrowser(test: suspend (E2eBrowser) -> Unit) = CoroutineScope(Dispatchers.Default).promise {
    withAuthenticatedPage { page ->
        usePlaywrightBrowser(page, test)
    }
}

internal fun withUnauthenticatedE2eBrowser(test: suspend (E2eBrowser) -> Unit) = CoroutineScope(Dispatchers.Default).promise {
    withUnauthenticatedPage { page ->
        usePlaywrightBrowser(page, test)
    }
}

private suspend fun usePlaywrightBrowser(page: Page, test: suspend (E2eBrowser) -> Unit) {
    val dialogs = mutableListOf<String>()
    val acceptDialog: (dynamic) -> Unit = { dialog ->
        dialogs += dialog.message().unsafeCast<String>()
        dialog.accept()
    }
    page.native.asDynamic().on("dialog", acceptDialog)
    try {
        test(PlaywrightE2eBrowser(page, dialogs))
    } finally {
        page.native.asDynamic().off("dialog", acceptDialog)
    }
}

private class PlaywrightE2eBrowser(private val page: Page, private val dialogs: MutableList<String>) : E2eBrowser {
    override suspend fun goTo(path: String) = page.goto(path)

    override suspend fun waitForText(text: String) {
        page.getByText(text, exact = true).findOne("text $text", timeoutMillis = 10_000)
            .waitForVisible(timeoutMillis = 10_000)
    }

    override fun button(name: String) = clickable(role("button", name))
    override fun link(name: String) = clickable(role("link", name))
    override fun checkbox(name: String): E2eCheckbox = object : E2eCheckbox, E2eClickable by clickable(role("checkbox", name)) {
        override suspend fun checked(): Boolean = role("checkbox", name).native.asDynamic().isChecked()
            .unsafeCast<Promise<Boolean>>().await()
    }

    override fun element(selector: String) = clickable(page.locator(selector))

    override fun textbox(name: String) = input(role("textbox", name))

    override fun combobox(name: String) = input(role("combobox", name))

    override fun select(name: String) = object : E2eSelect {
        override suspend fun selectOption(label: String) {
            role("combobox", name).native.asDynamic().selectOption(json("label" to label))
                .unsafeCast<Promise<Unit>>().await()
        }
        override suspend fun selectedLabel(): String = role("combobox", name).native.asDynamic()
            .locator("option:checked").evaluate(js("(element) => element.label"))
            .unsafeCast<Promise<String>>().await()
        override suspend fun waitForVisible() = role("combobox", name).waitForVisible(timeoutMillis = 10_000)
        override suspend fun isVisible(): Boolean = role("combobox", name).isVisible()
    }

    override suspend fun path() = URL(page.url).pathname
    override suspend fun origin() = URL(page.url).origin

    override suspend fun <T> evaluate(script: () -> T): T = page.native.evaluate(script).await()

    override suspend fun navigateBy(action: suspend () -> Unit): Navigation {
        val startPath = path()
        dialogs.clear()
        action()
        waitUntil(NAVIGATION_TIMEOUT_MILLIS.toLong()) { path() != startPath }
        return Navigation(path(), dialogs.toList())
    }

    private fun role(role: String, name: String) = page.getByRole(role, name = name, exact = true)
}

private fun clickable(locator: Locator) = object : E2eClickable {
    override suspend fun click() = locator.click()
    override suspend fun waitForVisible() = locator.waitForVisible(timeoutMillis = 10_000)
}

private fun input(locator: Locator) = object : E2eInput {
    override suspend fun waitForVisible() = locator.waitForVisible(timeoutMillis = 10_000)
    override suspend fun value(): String = locator.native.asDynamic().inputValue().unsafeCast<Promise<String>>().await()

    override suspend fun fill(value: String) {
        locator.native.asDynamic().fill(value).unsafeCast<Promise<Unit>>().await()
    }
}
