package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.wdio.WebdriverBrowser
import kotlinx.coroutines.await
import kotlin.test.Test

class WdioSignedInRunTest {
    @Test
    fun authenticatedEntriesReuseThePage() = asyncSetup(Unit) {
        withSignedInE2eTest {
            WebdriverBrowser.execute(
                null,
                js(
                    """(function() {
                const key = Object.keys(localStorage).find(k => k.endsWith('::@@user@@'));
                const value = JSON.parse(localStorage.getItem(key));
                value.fixtureMarker = 'retained';
                localStorage.setItem(key, JSON.stringify(value));
            })""",
                ),
            )
        }
    } exercise {
        var marker = ""
        withSignedInE2eTest {
            WebdriverBrowser.setUrl("/api/health")
            marker = WebdriverBrowser.execute(
                null,
                js(
                    """(function() {
                const key = Object.keys(localStorage).find(k => k.endsWith('::@@user@@'));
                const value = JSON.parse(localStorage.getItem(key));
                const marker = value.fixtureMarker || 'missing';
                delete value.fixtureMarker;
                localStorage.setItem(key, JSON.stringify(value));
                return marker;
            })""",
                ),
            ) as String
        }
        marker
    } verify { marker -> marker.assertIsEqualTo("retained") }

    @Test
    fun authenticatedEntryRestoresLoginAfterAnonymousEntry() = asyncSetup(Unit) {
        withSignedInE2eTest { }
        withUnauthenticatedE2eBrowser { }.await()
    } exercise {
        var path = ""
        withSignedInE2eTest {
            WebdriverBrowser.setUrl("")
            PartyListPage.waitForPage()
            path = WebdriverBrowser.currentUrl().pathname
        }
        path
    } verify { path -> path.assertIsEqualTo("/parties/") }
}
