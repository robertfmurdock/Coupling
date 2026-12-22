package com.zegreatrob.coupling.client

import com.zegreatrob.coupling.client.gql.DashboardPairsQuery
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.setup
import kotlin.test.Test

class DashboardPairsTest {
    @Test
    fun onlyNumericGitHubPortraitsSurviveAndQueryParametersAreRemoved() = setup(object {
        val portrait = "https://avatars.githubusercontent.com/u/123"
        val kai = PlayerId.new()
        val party = DashboardPairsQuery.Party(
            playerList = listOf(DashboardPairsQuery.PlayerList(kai, "Kai", "$portrait?v=4")),
            currentPairingSet = DashboardPairsQuery.CurrentPairingSet(
                listOf(
                    DashboardPairsQuery.Pair(
                        listOf(
                            DashboardPairsQuery.Player(kai, "Kai", null),
                            DashboardPairsQuery.Player(PlayerId.new(), "Lee", "https://avatars.githubusercontent.com/u/raw@example.org"),
                            DashboardPairsQuery.Player(PlayerId.new(), "Sam", "https://example.org/u/123"),
                        ),
                    ),
                ),
            ),
        )
    }) exercise {
        party.currentGroups()
    } verify { groups ->
        groups.single().map { it.imageURL }.assertIsEqualTo(listOf(portrait, null, null))
    }

    @Test
    fun currentRosterReplacesSavedDetailsWithoutRegroupingOrLosingRetiredPlayers() = setup(object {
        val ada = PlayerId.new()
        val lee = PlayerId.new()
        val sam = PlayerId.new()
        val oldPortrait = "https://avatars.githubusercontent.com/u/123"
        val party = DashboardPairsQuery.Party(
            playerList = listOf(
                DashboardPairsQuery.PlayerList(ada, "Adele", null),
                DashboardPairsQuery.PlayerList(ada, "Duplicate", null),
            ),
            currentPairingSet = DashboardPairsQuery.CurrentPairingSet(
                listOf(
                    DashboardPairsQuery.Pair(
                        listOf(
                            DashboardPairsQuery.Player(ada, "Ada", oldPortrait),
                            DashboardPairsQuery.Player(lee, "Lee", null),
                        ),
                    ),
                    DashboardPairsQuery.Pair(listOf(DashboardPairsQuery.Player(sam, "Sam", null))),
                ),
            ),
        )
    }) exercise {
        party.currentGroups()
    } verify { groups ->
        groups.map { group -> group.map { it.id to it.name } }
            .assertIsEqualTo(listOf(listOf(ada to "Adele", lee to "Lee"), listOf(sam to "Sam")))
        groups.first().first().imageURL.assertIsEqualTo(null)
    }
}
