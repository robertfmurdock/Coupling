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
