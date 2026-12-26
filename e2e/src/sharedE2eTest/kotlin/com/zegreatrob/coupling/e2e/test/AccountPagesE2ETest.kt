package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncTestTemplate
import kotlinx.coroutines.await
import kotlin.test.Test

private val signedInBrowser = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}

class AccountPagesE2ETest {
    @Test
    fun slackReturnWithoutAGrantShowsMissingParameters() = signedInBrowser {} exercise {
        goTo("/integration/slack/callback?error=access_denied")
        waitForText("Slack Install")
        waitUntil(5_000) { evaluate(pageText).contains("code and state missing") }
    } verify { }

    @Test
    fun discordReturnWithoutAGrantShowsCancellation() = signedInBrowser {} exercise {
        goTo("/integration/discord/callback?error=access_denied")
        waitForText("Discord Install")
        waitUntil(5_000) { evaluate(pageText).contains("Discord installation was cancelled or is incomplete. Please start again.") }
    } verify { }

    @Test
    fun aboutPageWillRenderSuccessfully() = signedInBrowser {} exercise {
        goTo("/about")
        waitForText("About This App")
    } verify { }

    @Test
    fun loadingWillShowBasicInformationAboutTheUser() = signedInBrowser {} exercise {
        goTo("/user")
        waitForText("User Config")
        textbox("User Email").waitForVisible()
        textbox("User Email").value()
    } verify { email ->
        email.assertIsEqualTo(PRIMARY_AUTHORIZED_USERNAME)
    }
}

private val pageText: () -> String = js("(function() { return document.body.innerText; })")
