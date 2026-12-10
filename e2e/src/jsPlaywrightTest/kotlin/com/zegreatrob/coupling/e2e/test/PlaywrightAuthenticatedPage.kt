package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.testlogging.withTestDiagnostics
import com.zegreatrob.wrapper.playwright.Page
import com.zegreatrob.wrapper.playwright.findOne
import com.zegreatrob.wrapper.playwright.withPlaywrightPage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.promise
import kotlinx.coroutines.withContext
import kotlin.js.Promise

/**
 * Runs [test] on the run's signed-in page under the WDIO browser log policy, retaining a shareable trace if it fails.
 * Tests share the page, so browser state carries over. Each test's listeners are removed and the page is sent to
 * about:blank afterwards, so later activity is not attributed to the next test.
 */
internal suspend fun <T> withAuthenticatedPage(test: suspend (Page) -> T): T {
    val run = signedInRun.await()
    val page = run.page
    val browserLog = BrowserLogPolicy.listen(page)
    var failure: Throwable? = null
    try {
        return withShareableTrace(page, run.tokens, configuredTracePath()) {
            withTestDiagnostics({ browserLog.check() }) { test(page) }
        }
    } catch (problem: Throwable) {
        failure = problem
        throw problem
    } finally {
        withContext(NonCancellable) {
            browserLog.stop()
            runCatching { page.goto("about:blank") }.exceptionOrNull()?.let { reset ->
                failure?.addSuppressed(reset) ?: throw reset
            }
        }
    }
}

private class SignedInRun(val page: Page, val tokens: Set<String>)

private val signedInRun: Deferred<SignedInRun> by lazy {
    val ready = CompletableDeferred<SignedInRun>()
    val runEnded = CompletableDeferred<Unit>()
    val holder = CoroutineScope(Dispatchers.Default).launch {
        runCatching {
            withPlaywrightPage(failureTracePath = null) { page ->
                ready.complete(signIn(page))
                runEnded.await()
            }
        }.onFailure { ready.completeExceptionally(it) }
    }
    val afterAll = js("globalThis.after").unsafeCast<((() -> Promise<Unit>) -> Unit)?>()
    checkNotNull(afterAll) { "The shared signed-in page closes in Mocha's after hook" }
    afterAll {
        CoroutineScope(Dispatchers.Default).promise {
            runEnded.complete(Unit)
            holder.join()
        }
    }
    ready
}

private suspend fun signIn(page: Page): SignedInRun {
    val storage = TestLogin.auth0Storage()
    val tokens = setOf(
        storage.asDynamic().auth0Cache.body.access_token as String,
        storage.asDynamic().auth0IdCache.id_token as String,
    )
    val browserLog = BrowserLogPolicy.listen(page)
    page.goto("/api/health")
    val hasNoAuth0IdToken: (String) -> Boolean = js("(key) => localStorage.getItem(key) === null")
    check(page.native.evaluate(hasNoAuth0IdToken, storage["idCacheKey"] as String).await()) {
        "Auth0 state leaked into a new Playwright context"
    }
    val seedAuth0Storage: (String) -> Unit = js(
        """
        (serializedStorage) => {
            const storage = JSON.parse(serializedStorage);
            sessionStorage.setItem('animationDisabled', 'true');
            sessionStorage.setItem('thirdPartyAvatarsDisabled', 'true');
            localStorage.setItem(storage.cacheKey, JSON.stringify(storage.auth0Cache));
            localStorage.setItem(storage.idCacheKey, JSON.stringify(storage.auth0IdCache));
        }
        """,
    )
    // Recording starts per test, after this seeding, so traces omit the evaluated cache arguments.
    page.native.evaluate(seedAuth0Storage, JSON.stringify(storage)).await()
    page.goto("/")
    page.getByText("Party List", exact = true)
        .findOne("Party List title", timeoutMillis = 30_000)
        .waitForVisible(timeoutMillis = 30_000)
    browserLog.check()
    browserLog.stop()
    page.goto("about:blank")
    return SignedInRun(page, tokens)
}
