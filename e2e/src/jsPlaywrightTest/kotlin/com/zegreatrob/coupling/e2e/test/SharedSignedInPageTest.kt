package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.playwright.Page
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds

class SharedSignedInPageTest {

    @Test
    fun aLateBrowserWarningFromOneTestDoesNotFailTheNext() = asyncSetup(object {
        val warnSoon: () -> Unit = js("(function() { setTimeout(function() { console.warn('late warning') }, 300); })")
    }) {
        withAuthenticatedPage { page ->
            page.goto("/api/health")
            page.native.evaluate(warnSoon).await()
        }
    } exercise {
        runCatching { withAuthenticatedPage { delay(600.milliseconds) } }
    } verify { result ->
        result.exceptionOrNull()?.message.assertIsEqualTo(null)
    }

    @Test
    fun aFinishedTestLeavesTheSharedPageBlankWithoutItsListeners() = asyncSetup(object {
        lateinit var page: Page
        var consoleListenersDuringTest = 0
    }) exercise {
        withAuthenticatedPage { sharedPage ->
            page = sharedPage
            consoleListenersDuringTest = sharedPage.consoleListenerCount()
        }
    } verify {
        (page.url to page.consoleListenerCount())
            .assertIsEqualTo("cpl-110-intentional-ci-failure" to consoleListenersDuringTest - 1)
    }
}

private fun Page.consoleListenerCount() = native.asDynamic().listenerCount("console").unsafeCast<Int>()
