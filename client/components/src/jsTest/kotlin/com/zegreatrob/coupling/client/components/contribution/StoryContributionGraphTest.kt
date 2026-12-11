package com.zegreatrob.coupling.client.components.contribution

import com.zegreatrob.coupling.client.components.graphing.ContributionWindow
import com.zegreatrob.coupling.stubmodel.stubContribution
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.minassert.assertIsNotEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.render
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.screen
import kotlinx.datetime.LocalDate
import kotlin.test.Test

class StoryContributionGraphTest {
    @Test
    fun dividesContributionAcrossDistinctStoryIds() = asyncSetup(object {
        val contribution = stubContribution().copy(
            story = "CPL-1, team, issue, CPL-1",
            storyIds = listOf("CPL-1", "team, issue", "CPL-1", ""),
        )
    }) exercise {
        dateContributionCountByStory(LocalDate(2026, 11, 19), listOf(contribution), false, true)
    } verify { point ->
        listOf(point.asDynamic()["story:CPL-1"] as Double, point.asDynamic()["story:team, issue"] as Double)
            .assertIsEqualTo(listOf(0.5, 0.5))
    }

    @Test
    fun storyIdsCanMatchChartCoordinateNames() = asyncSetup(object {
        val contribution = stubContribution().copy(storyIds = listOf("x", "y"))
    }) exercise {
        dateContributionCountByStory(LocalDate(2026, 11, 19), listOf(contribution), false, true)
    } verify { point ->
        listOf(point.asDynamic()["story:x"] as Double, point.asDynamic()["story:y"] as Double)
            .assertIsEqualTo(listOf(0.5, 0.5))
    }

    @Test
    fun calculatesSharesAfterDividingMultiStoryContributions() = asyncSetup(object {
        val shared = stubContribution().copy(storyIds = listOf("one", "two"))
        val single = stubContribution().copy(storyIds = listOf("one"))
    }) exercise {
        dateContributionCountByStory(LocalDate(2026, 11, 19), listOf(shared, single), true, true)
    } verify { point ->
        listOf(point.asDynamic()["story:one"] as Double, point.asDynamic()["story:two"] as Double)
            .assertIsEqualTo(listOf(0.75, 0.25))
    }

    @Test
    fun willRenderWithEmptyData() = asyncSetup(object {
    }) exercise {
        render {
            StoryContributionGraph(emptyList(), ContributionWindow.All, false, false, emptyList())
        }
    } verify {
        screen.findByTestId("contribution-graph")
            .assertIsNotEqualTo(null)
    }
}
