package com.zegreatrob.coupling.client.components.graphing.contribution

import com.zegreatrob.coupling.model.ContributionReport
import com.zegreatrob.coupling.model.Record
import com.zegreatrob.coupling.model.pairassignmentdocument.pairOf
import com.zegreatrob.coupling.model.party.with
import com.zegreatrob.coupling.stubmodel.stubContribution
import com.zegreatrob.coupling.stubmodel.stubPartyId
import com.zegreatrob.coupling.stubmodel.stubPlayer
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import kotlin.test.Test
import kotlin.time.Instant

class StoryEaseGraphTest {
    @Test
    fun groupsContributionsByExactStoryIds() = asyncSetup(object {
        val partyId = stubPartyId()
        val contribution = stubContribution().copy(
            story = "CPL-1, team, issue, CPL-1",
            storyIds = listOf("CPL-1", "team, issue", "CPL-1", ""),
        )
        val report = ContributionReport(
            partyId = partyId,
            contributions = listOf(Record(partyId.with(contribution), null, false, Instant.DISTANT_PAST)),
            count = 1,
            contributors = emptyList(),
        )
        val reports = listOf(pairOf(stubPlayer()) to report)
    }) exercise {
        reports.contributionsByStory(useStoryIds = true)
    } verify { result ->
        result.assertIsEqualTo(mapOf("CPL-1" to listOf(contribution), "team, issue" to listOf(contribution)))
    }

    @Test
    fun keepsLegacyScalarWholeWhenUsingStoryIds() = asyncSetup(object {
        val partyId = stubPartyId()
        val contribution = stubContribution().copy(story = "legacy, opaque", storyIds = null)
        val report = ContributionReport(
            partyId = partyId,
            contributions = listOf(Record(partyId.with(contribution), null, false, Instant.DISTANT_PAST)),
            count = 1,
            contributors = emptyList(),
        )
        val reports = listOf(pairOf(stubPlayer()) to report)
    }) exercise {
        reports.contributionsByStory(useStoryIds = true)
    } verify { result ->
        result.assertIsEqualTo(mapOf("legacy, opaque" to listOf(contribution)))
    }
}
