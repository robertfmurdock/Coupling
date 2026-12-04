package com.zegreatrob.coupling.client

import com.zegreatrob.coupling.client.components.aboutPageContent
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.testinglibrary.react.RoleOptions
import kotlinx.coroutines.await
import kotlin.test.AfterTest
import kotlin.test.Test

class AboutPageTest {
    @AfterTest
    fun cleanUp() = cleanup()

    @Test
    fun showsTheRunningClientVersionFromConfig() = asyncSetup(object {
        val runningVersion = "1.1.974"
    }) exercise {
        renderNavigation { AboutPage { config = testClientConfig(clientVersion = runningVersion) } }
        waitFor { screen.getByRole("heading", RoleOptions(name = "About This App")) }.await()
    } verify {
        screen.getByText("Client $runningVersion")
    }

    @Test
    fun showsTheClientVersionBelowThePlayerCards() = asyncSetup() exercise {
        renderNavigation {
            aboutPageContent {
                clientVersion = "1.1.974"
                +"Article content"
            }
        }
    } verify {
        val label = screen.getByText("Client 1.1.974")
        val lastCardName = screen.getByText("Autumn")
        (label.getBoundingClientRect().top >= lastCardName.getBoundingClientRect().bottom)
            .assertIsEqualTo(true, "Version sits below the player cards")
    }

    @Test
    fun clientVersionMeetsNormalTextContrastOnTheFrame() = asyncSetup() exercise {
        renderNavigation {
            aboutPageContent { clientVersion = "development" }
        }
    } verify {
        val ratio = screen.getByText("Client development").textContrastAgainstNearestBackground()
        (ratio >= 4.5).assertIsEqualTo(true, "Version contrast is $ratio; normal text requires at least 4.5:1")
    }
}
