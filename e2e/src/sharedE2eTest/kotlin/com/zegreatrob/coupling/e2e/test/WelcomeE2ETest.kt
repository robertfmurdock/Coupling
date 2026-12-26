package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncTestTemplate
import kotlinx.coroutines.await
import kotlin.test.Test

private val unauthenticatedBrowser = asyncTestTemplate<E2eBrowser> { test ->
    withUnauthenticatedE2eBrowser { browser -> test(browser) }.await()
}

class WelcomeE2ETest {
    @Test
    fun welcomeLoadsWithAuthorizedReleaseScripts() = unauthenticatedBrowser {
        goTo("/welcome")
    } exercise {
        button("Come on in!").waitForVisible()
        evaluate(releaseScriptsAuthorized)
    } verify { authorized ->
        authorized.assertIsEqualTo(true)
    }

    @Test
    fun whenTheEnterButtonIsPressedWillRedirectToAuth0() = unauthenticatedBrowser {
        goTo("/welcome")
        button("Come on in!").waitForVisible()
        button("Come on in!").click()
    } exercise {
        button("Login").click()
        waitUntil(10_000) { origin() == "https://zegreatrob.us.auth0.com" }
        origin()
    } verify { origin ->
        origin.assertIsEqualTo("https://zegreatrob.us.auth0.com")
    }
}

private val releaseScriptsAuthorized: () -> Boolean = js(
    """(function() {
        const nonce = document.querySelector('meta[property="csp-nonce"]').nonce;
        return !!nonce && nonce !== '__CSP_NONCE__' &&
            document.querySelector('script[type="importmap"]').nonce === nonce &&
            document.querySelector('script[type="module"][src]').nonce === nonce &&
            document.querySelector('script[src^="https://kit.fontawesome.com/"]').nonce === nonce &&
            document.querySelector('script[src^="https://www.googletagmanager.com/"]').nonce === nonce &&
            Array.from(document.querySelectorAll('script:not([src])')).every(script => script.nonce === nonce);
    })""",
)
