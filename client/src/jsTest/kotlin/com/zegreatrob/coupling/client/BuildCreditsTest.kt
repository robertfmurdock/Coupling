package com.zegreatrob.coupling.client

import com.zegreatrob.coupling.stubmodel.stubPlayer
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.setup
import kotlin.test.Test

class BuildCreditsTest {
    @Test
    fun contributionIdentifiesWhichSamToCredit() = setup(object {
        val otherSam = stubPlayer().copy(name = "Sam")
        val contributor = stubPlayer().copy(name = "Sam")
        val roster = listOf(otherSam, contributor)
    }) exercise {
        buildCredits("Sam", listOf("Lee"), roster, listOf(contributor.id))
    } verify { credits ->
        credits.assertIsEqualTo(listOf(BuildCredit("Contributor", "Sam", contributor)))
    }

    @Test
    fun partialContributionKeepsTheKnownPlayerWithoutGuessingWhoElseParticipated() = setup(object {
        val known = stubPlayer().copy(name = "Sam")
        val reported = stubPlayer().copy(name = "Lee")
    }) exercise {
        buildCredits("Lee", emptyList(), listOf(known, reported), listOf(null, known.id))
    } verify { credits ->
        credits.assertIsEqualTo(
            listOf(
                BuildCredit("Contributor", "Unknown", null),
                BuildCredit("Contributor", "Sam", known),
            ),
        )
    }

    @Test
    fun noRecognizedIdsUsesUniqueNamesAndPreservesRolesAndRepeatedCredits() = setup(object {
        val lee = stubPlayer().copy(name = "Lee")
        val roster = listOf(lee, stubPlayer().copy(name = "Sam"), stubPlayer().copy(name = "Sam"))
        val retired = stubPlayer()
    }) exercise {
        buildCredits("Lee", listOf("Sam", "Jo", "Lee"), roster, listOf(retired.id))
    } verify { credits ->
        credits.assertIsEqualTo(
            listOf(
                BuildCredit("Author", "Lee", lee),
                BuildCredit("Co-author", "Sam", null),
                BuildCredit("Co-author", "Jo", null),
                BuildCredit("Co-author", "Lee", lee),
            ),
        )
    }

    @Test
    fun coAuthorRemainsReadableWithoutAnAuthorOrRoster() = setup() exercise {
        buildCredits(null, listOf("Lee"), emptyList(), emptyList())
    } verify { credits ->
        credits.assertIsEqualTo(listOf(BuildCredit("Co-author", "Lee", null)))
    }
}
