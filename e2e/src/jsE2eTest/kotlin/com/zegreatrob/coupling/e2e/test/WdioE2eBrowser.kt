package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.wrapper.wdio.WebdriverBrowser
import com.zegreatrob.wrapper.wdio.WebdriverElement
import com.zegreatrob.wrapper.wdio.browser
import com.zegreatrob.wrapper.wdio.testing.library.RoleOptions
import com.zegreatrob.wrapper.wdio.testing.library.TestingLibraryBrowser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.promise
import kotlin.js.Promise

internal fun withE2eBrowser(test: suspend (E2eBrowser) -> Unit) = CoroutineScope(Dispatchers.Default).promise {
    withSignedInE2eTest {
        useWdioBrowser(test)
    }
}

internal fun withUnauthenticatedE2eBrowser(test: suspend (E2eBrowser) -> Unit) = CoroutineScope(Dispatchers.Default).promise {
    withE2eTestLifecycle {
        invalidateSignedInRun()
        WebdriverBrowser.setLocation("/api/health")
        WebdriverBrowser.execute(null, js("(function() { localStorage.clear(); sessionStorage.setItem('animationDisabled', 'true'); })"))
        useWdioBrowser(test)
    }
}

private suspend fun useWdioBrowser(test: suspend (E2eBrowser) -> Unit) {
    val dialogs = mutableListOf<String>()
    val acceptDialog: (dynamic) -> Promise<Any?> = { dialog ->
        dialogs += dialog.message().unsafeCast<String>()
        dialog.accept().unsafeCast<Promise<Any?>>()
    }
    browser.on("dialog", acceptDialog)
    try {
        test(WdioE2eBrowser(dialogs))
    } finally {
        browser.removeListener("dialog", acceptDialog)
    }
}

private class WdioE2eBrowser(private val dialogs: MutableList<String>) : E2eBrowser {
    override suspend fun goTo(path: String) = WebdriverBrowser.setLocation(path)

    override suspend fun waitForText(text: String) {
        WebdriverBrowser.waitUntil({ TestingLibraryBrowser.getByText(text).isDisplayed() }, 10_000, "text $text")
    }

    override fun button(name: String) = clickable { byRole("button", name) }
    override fun link(name: String) = clickable { byRole("link", name) }
    override fun checkbox(name: String): E2eCheckbox = object : E2eCheckbox, E2eClickable by clickable(find = { byRole("checkbox", name) }) {
        override suspend fun checked() = byRole("checkbox", name).isSelected()
    }

    override fun element(selector: String) = clickable(selector) { WebdriverElement(selector) }

    override fun textbox(name: String) = input { byRole("textbox", name) }

    override fun combobox(name: String) = input { byRole("combobox", name) }

    override fun select(name: String) = object : E2eSelect {
        override suspend fun selectOption(label: String) = byRole("combobox", name).selectByVisibleText(label)
        override suspend fun selectedLabel(): String = byRole("combobox", name).element("option:checked")
            .innerElement().asDynamic().getProperty("label").unsafeCast<Promise<String>>().await()
        override suspend fun waitForVisible() = clickable { byRole("combobox", name) }.waitForVisible()
        override suspend fun isVisible() = TestingLibraryBrowser.queryByRole("combobox", RoleOptions(name = name)).isPresent()
    }

    override suspend fun path() = WebdriverBrowser.currentUrl().pathname
    override suspend fun origin() = WebdriverBrowser.currentUrl().origin

    override suspend fun <T> evaluate(script: () -> T): T = WebdriverBrowser.execute(null, script.unsafeCast<(dynamic) -> dynamic>())
        .unsafeCast<T>()

    override suspend fun navigateBy(action: suspend () -> Unit): Navigation {
        val startPath = path()
        dialogs.clear()
        action()
        // WebDriver rejects commands while a dialog is open, until the listener accepts it.
        waitUntil(NAVIGATION_TIMEOUT_MILLIS.toLong()) { runCatching { path() != startPath }.getOrDefault(false) }
        return Navigation(path(), dialogs.toList())
    }
}

private suspend fun byRole(role: String, name: String) = TestingLibraryBrowser.getByRole(role, RoleOptions(name = name))

private fun clickable(description: String = "element", find: suspend () -> WebdriverElement) = object : E2eClickable {
    override suspend fun click() = find().click()
    override suspend fun waitForVisible() {
        WebdriverBrowser.waitUntil({ find().isDisplayed() }, 10_000, "$description to be visible")
    }
}

private fun input(find: suspend () -> WebdriverElement) = object : E2eInput {
    override suspend fun waitForVisible() = clickable(find = find).waitForVisible()
    override suspend fun value(): String = find().innerElement().asDynamic().getValue().unsafeCast<Promise<String>>().await()

    override suspend fun fill(value: String) {
        // WDIO's clearValue doesn't reach React, so an empty value is entered as a blank one.
        if (value.isEmpty()) find().clearSetValue(" ")
        find().clearSetValue(value)
    }
}
