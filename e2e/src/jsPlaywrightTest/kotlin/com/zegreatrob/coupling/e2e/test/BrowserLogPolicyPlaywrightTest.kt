package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.playwright.Page
import com.zegreatrob.wrapper.playwright.withPlaywrightPage
import kotlinx.coroutines.await
import kotlin.js.Promise
import kotlin.js.json
import kotlin.test.Test

class BrowserLogPolicyPlaywrightTest {
    @Test
    fun consoleWarningFailsTheCheck() = asyncSetup(object {
        val script = "console.warn('pilot warning')"
    }) exercise {
        checkPageWithScript(script)
    } verify { failure ->
        failure.assertIsEqualTo("Browser reported warnings or errors: [\"pilot warning\"]")
    }

    @Test
    fun structuredErrorLoggedAtInfoFailsTheCheck() = asyncSetup(object {
        val script = """console.info(JSON.stringify({ level: 'ERROR', message: 'structured failure' }))"""
    }) exercise {
        checkPageWithScript(script)
    } verify { failure ->
        failure.assertIsEqualTo(
            "Browser reported warnings or errors: [\"{\\\"level\\\":\\\"ERROR\\\",\\\"message\\\":\\\"structured failure\\\"}\"]",
        )
    }

    @Test
    fun uncaughtPageErrorFailsTheCheck() = asyncSetup(object {
        val script = "throw new Error('uncaught pilot error')"
    }) exercise {
        checkPageWithScript(script)
    } verify { failure ->
        failure.assertIsEqualTo("Browser reported warnings or errors: [\"Error: uncaught pilot error\"]")
    }

    @Test
    fun informationalOutputPassesTheCheck() = asyncSetup(object {
        val script = "console.log('pilot information')"
    }) exercise {
        checkPageWithScript(script)
    } verify { failure ->
        failure.assertIsEqualTo(null)
    }
}

private suspend fun checkPageWithScript(script: String): String? = withPlaywrightPage(failureTracePath = null) { page ->
    val browserLog = BrowserLogPolicy.listen(page)
    page.serveAndOpen("<p>Log page</p><script>$script</script>")
    runCatching { browserLog.check() }.exceptionOrNull()?.message
}

private suspend fun Page.serveAndOpen(html: String) {
    val servePage: (dynamic) -> Promise<Unit> = { route ->
        route.fulfill(json("status" to 200, "contentType" to "text/html", "body" to html))
    }
    native.asDynamic().route("**/log-page", servePage).unsafeCast<Promise<Unit>>().await()
    goto("/log-page")
}
