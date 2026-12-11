package com.zegreatrob.coupling.client.components.contribution

import com.zegreatrob.coupling.client.components.MemoryRouter
import com.zegreatrob.coupling.stubmodel.stubContribution
import com.zegreatrob.coupling.stubmodel.stubPartyId
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.render
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.screen
import com.zegreatrob.wrapper.testinglibrary.react.external.RenderOptions
import kotlin.test.Test

class ContributionCardTest {
    @Test
    fun displaysEachStoryIdSeparately() = asyncSetup(object {
        val partyId = stubPartyId()
        val contribution = stubContribution().copy(
            story = "CPL-117, team, issue",
            storyIds = listOf("CPL-117", "team, issue"),
            link = null,
        )
    }) exercise {
        render(RenderOptions(wrapper = MemoryRouter)) {
            ContributionCard(partyId, contribution, emptyList(), null, true)
        }
    } verify {
        listOf(screen.queryByText("CPL-117")?.textContent, screen.queryByText("team, issue")?.textContent)
            .assertIsEqualTo(listOf("CPL-117", "team, issue"))
    }

    @Test
    fun displaysLegacyStoryAsOneValue() = asyncSetup(object {
        val partyId = stubPartyId()
        val contribution = stubContribution().copy(story = "legacy, opaque", storyIds = null, link = null)
    }) exercise {
        render(RenderOptions(wrapper = MemoryRouter)) {
            ContributionCard(partyId, contribution, emptyList(), null, true)
        }
    } verify {
        screen.queryByText("legacy, opaque")?.textContent.assertIsEqualTo("legacy, opaque")
    }

    @Test
    fun defaultCardKeepsLegacyDisplay() = asyncSetup(object {
        val partyId = stubPartyId()
        val contribution = stubContribution().copy(
            story = "CPL-117, team, issue",
            storyIds = listOf("CPL-117", "team, issue"),
            link = null,
        )
    }) exercise {
        render(RenderOptions(wrapper = MemoryRouter)) {
            ContributionCard(partyId, contribution, emptyList(), null, false)
        }
    } verify {
        screen.queryByText("CPL-117, team, issue")?.textContent.assertIsEqualTo("CPL-117, team, issue")
    }
}
