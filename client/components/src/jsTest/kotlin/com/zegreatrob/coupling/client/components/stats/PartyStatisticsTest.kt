package com.zegreatrob.coupling.client.components.stats

import com.zegreatrob.coupling.client.components.TestRouter
import com.zegreatrob.coupling.model.PlayerPair
import com.zegreatrob.coupling.model.Record
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyElement
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.stubmodel.record
import com.zegreatrob.coupling.stubmodel.stubPartyId
import com.zegreatrob.coupling.stubmodel.stubPlayer
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.testmints.setup
import com.zegreatrob.wrapper.testinglibrary.react.RoleOptions
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.render
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.screen
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.within
import com.zegreatrob.wrapper.testinglibrary.react.external.RenderOptions
import com.zegreatrob.wrapper.testinglibrary.userevent.UserEvent
import kotools.types.text.toNotBlankString
import org.w3c.dom.HTMLElement
import org.w3c.dom.asList
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class PartyStatisticsTest {

    @Test
    fun partnerHistoryShowsSavedGroupsInOrderAndCountsEachPartnerOnce() = asyncSetup(object {
        val actor = UserEvent.setup()
        val alex = stubPlayer().copy(name = "Alex")
        val blair = stubPlayer().copy(name = "Blair")
        val former = AssignedPlayer(stubPlayer().id, "Casey")
        val a = AssignedPlayer(alex.id, "Old name")
        val b = AssignedPlayer(blair.id, "Blair")
        val spins = listOf(
            PartnerSpin(Instant.fromEpochSeconds(1), listOf(listOf(a, b))),
            PartnerSpin(Instant.fromEpochSeconds(3), listOf(listOf(a, b, former))),
            PartnerSpin(Instant.fromEpochSeconds(2), listOf(listOf(b))),
        )
    }) {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyStatistics(PartyDetails(stubPartyId()), listOf(alex, blair), emptyList(), 1, null, partnerHistory = spins)
        }
    } exercise {
        actor.click(screen.getByRole("button", RoleOptions(name = "Partner history")))
    } verify {
        val table = screen.getByRole("table")
        table.querySelectorAll("tbody tr").asList().map { row ->
            (row as HTMLElement).querySelectorAll("th, td").asList().map { cell ->
                cell.childNodes.asList().map { it.textContent }
            }
        }.assertIsEqualTo(
            listOf(
                listOf(listOf("Alex"), listOf("2"), listOf("Blair", "Casey"), listOf("No entry"), listOf("Blair")),
                listOf(listOf("Blair"), listOf("2"), listOf("Alex", "Casey"), listOf("Solo"), listOf("Alex")),
            ),
        )
    }

    @Test
    fun shorterWindowDropsOlderPartnersAndKeepsSameNamePlayersDistinct() = asyncSetup(object {
        val actor = UserEvent.setup()
        val player = stubPlayer().copy(name = "Pat")
        val pat = AssignedPlayer(player.id, player.name)
        val partners = listOf("Former", "Sam", "Sam").mapIndexed { index, name ->
            AssignedPlayer(PlayerId("partner-$index".toNotBlankString().getOrThrow()), name)
        }
        val spins = (0..5).map { index ->
            val partner = partners[if (index == 0) 0 else 1 + index % 2]
            PartnerSpin(Instant.fromEpochSeconds(index.toLong()), listOf(listOf(pat, partner)))
        }
    }) {
        render { PartnerHistory(listOf(player), spins) }
    } exercise {
        actor.selectOptions(screen.getByRole("combobox", RoleOptions(name = "Saved spins to show")), "5")
    } verify {
        val cells = screen.getByRole("table").querySelectorAll("tbody td").asList().map { it.textContent }
        cells.assertIsEqualTo(listOf("2", "Sam (2)", "Sam (1)", "Sam (2)", "Sam (1)", "Sam (2)"))
    }

    @Test
    fun emptyPartnerHistoryDistinguishesNoSpinsFromAnUnavailableView() = asyncSetup(object {
        val actor = UserEvent.setup()
    }) {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyStatistics(PartyDetails(stubPartyId()), listOf(stubPlayer()), emptyList(), 1, null, partnerHistory = emptyList())
        }
    } exercise {
        actor.click(screen.getByText("Partner history"))
    } verify {
        screen.getByText("No saved spins yet.")
    }

    @Test
    fun heatmapCellDescribesPairingsAgainstTheBaseline() = asyncSetup(object {
        val players = listOf(stubPlayer().copy(name = "Alex"), stubPlayer().copy(name = "Blair"))
        val party = PartyDetails(PartyId("cell-baseline"), name = "Cell baseline example")
        val pairs = listOf(
            PlayerPair(players.map { record(party.id, it) }, recentTimesPaired = 4, spinsSinceLastPaired = 0, pairAssignmentHistory = emptyList()),
        )
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyStatistics(party, players, pairs, 1, null, savedSpinCount = 2)
        }
    } verify {
        val description = "Alex / Blair. Recent pairings: 4. Even split: 2.0 per pair. 2.0 more than an even split. Spins since last paired: 0."
        val cell = screen.findByRole("img", RoleOptions(name = description))
        cell.getAttribute("title").assertIsEqualTo(description)
    }

    @Test
    fun heatmapExplainsAnEvenSplitForAnEmptyHistory() = setup(object {
        val players = listOf(stubPlayer(), stubPlayer(), stubPlayer(), stubPlayer())
        val party = PartyDetails(PartyId("baseline"), name = "Baseline example")
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyStatistics(party, players, emptyList(), 3, null, savedSpinCount = 0)
        }
    } verify {
        screen.queryByText("Partner history").assertIsEqualTo(null)
        val scorecard = screen.getByRole("group", RoleOptions(name = "Pairing distribution"))
        within(scorecard).getByText("0.0")
        within(scorecard).getByText("0 saved spins")
        within(scorecard).getByText("3 spins / rotation")
    }

    @Test
    fun willShowPairings() = setup(object {
        val players = listOf(
            stubPlayer().copy(name = "Harry"),
            stubPlayer().copy(name = "Larry"),
            stubPlayer().copy(name = "Curly"),
            stubPlayer().copy(name = "Moe"),
        )
        val party = PartyDetails(PartyId("1"), name = "Mathematica")
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyStatistics(
                party = party,
                players = players,
                pairs = listOf(
                    PlayerPair(
                        pairList(players[0], players[2]),
                        spinsSinceLastPaired = null,
                        pairAssignmentHistory = emptyList(),
                    ),
                    PlayerPair(
                        pairList(players[0], players[3]),
                        spinsSinceLastPaired = null,
                        pairAssignmentHistory = emptyList(),
                    ),
                    PlayerPair(
                        pairList(players[0], players[1]),
                        spinsSinceLastPaired = 0,
                        pairAssignmentHistory = emptyList(),
                    ),
                    PlayerPair(
                        pairList(players[1], players[2]),
                        spinsSinceLastPaired = null,
                        pairAssignmentHistory = emptyList(),
                    ),
                    PlayerPair(
                        pairList(players[1], players[3]),
                        spinsSinceLastPaired = null,
                        pairAssignmentHistory = emptyList(),
                    ),
                    PlayerPair(
                        pairList(players[2], players[3]),
                        spinsSinceLastPaired = 0,
                        pairAssignmentHistory = emptyList(),
                    ),
                ),
                spinsUntilFullRotation = 0,
                medianSpinDuration = null,
            )
        }
    } verify { result ->
        result.baseElement.querySelectorAll("[data-pair-report]")
            .asList()
            .map { it as HTMLElement }
            .map { it.getAttribute("data-pair-report") }
            .assertIsEqualTo(
                listOf(
                    "Harry-Curly",
                    "Harry-Moe",
                    "Larry-Curly",
                    "Larry-Moe",
                    "Harry-Larry",
                    "Curly-Moe",
                ),
            )
        result.baseElement.querySelectorAll("[data-time-since-last-pair]")
            .asList()
            .map { it as HTMLElement }
            .map { it.textContent }
            .assertIsEqualTo(
                listOf(
                    "Never Paired",
                    "Never Paired",
                    "Never Paired",
                    "Never Paired",
                    "0",
                    "0",
                ),
            )
    }

    private fun pairList(player1: Player, player2: Player): List<Record<PartyElement<Player>>> = listOf(player1, player2)
        .map {
            Record(
                PartyElement(stubPartyId(), it),
                "test".toNotBlankString().getOrThrow(),
                false,
                Instant.DISTANT_PAST,
            )
        }

    @Test
    fun sendsPlayerHeatDataToSubComponent() = setup(object {
        val players = listOf(
            stubPlayer().copy(name = "Harry"),
            stubPlayer().copy(name = "Larry"),
            stubPlayer().copy(name = "Curly"),
            stubPlayer().copy(name = "Moe"),
        )
        val party = PartyDetails(PartyId("2"), name = "Mathematica")
        val heatmapData = listOf(
            listOf(null, 1.0, 0.0, 0.0),
            listOf(1.0, null, 0.0, 0.0),
            listOf(0.0, 0.0, null, 1.0),
            listOf(0.0, 0.0, 1.0, null),
        )
        val pairs = listOf(
            PlayerPair(
                listOf(players[0], players[1]).toRecords(party.id),
                recentTimesPaired = 1,
                pairAssignmentHistory = emptyList(),
            ),
            PlayerPair(
                listOf(players[0], players[2]).toRecords(party.id),
                recentTimesPaired = 0,
                pairAssignmentHistory = emptyList(),
            ),
            PlayerPair(
                listOf(players[0], players[3]).toRecords(party.id),
                recentTimesPaired = 0,
                pairAssignmentHistory = emptyList(),

            ),
            PlayerPair(
                listOf(players[1], players[2]).toRecords(party.id),
                recentTimesPaired = 0,
                pairAssignmentHistory = emptyList(),
            ),
            PlayerPair(
                listOf(players[1], players[3]).toRecords(party.id),
                recentTimesPaired = 0,
                pairAssignmentHistory = emptyList(),
            ),
            PlayerPair(
                listOf(players[2], players[3]).toRecords(party.id),
                recentTimesPaired = 1,
                pairAssignmentHistory = emptyList(),
            ),
        )
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyStatistics(party, players, pairs, 0, null)
        }
    } verify { wrapper ->
        wrapper.baseElement.querySelector("[data-heatmap]")
            .let { it as org.w3c.dom.HTMLDivElement }
            .getAttribute("data-heatmap")
            .assertIsEqualTo(
                heatmapData.joinToString(",") {
                    "[${it.joinToString(",")}]"
                },
            )
    }

    @Test
    fun willShowBasicStatisticsOnSubComponent() = setup(object {
        val players = listOf(
            stubPlayer().copy(name = "Harry"),
            stubPlayer().copy(name = "Larry"),
            stubPlayer().copy(name = "Curly"),
            stubPlayer().copy(name = "Moe"),
        )
        val party = PartyDetails(PartyId("2"), name = "Mathematica")
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyStatistics(party, players, emptyList(), 3, null)
        }
    } verify {
        within(screen.getByText("Spins Until Full Rotation:").parentElement)
            .getByText("3")
        within(screen.getByText("Number of Active Players:").parentElement)
            .getByText("4")
    }

    @Test
    fun willShowTheMedianSpinTimeOnSubComponent() = setup(object {
        val players = listOf(
            stubPlayer().copy(name = "Harry"),
            stubPlayer().copy(name = "Larry"),
            stubPlayer().copy(name = "Curly"),
            stubPlayer().copy(name = "Moe"),
        )
        val party = PartyDetails(PartyId("2"), name = "Mathematica")
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyStatistics(party, players, emptyList(), 0, 2.days)
        }
    } verify {
        within(screen.getByText("Median Spin Duration:").parentElement)
            .getByText("2 days")
    }
}

private fun <E> List<E>.toRecords(id: PartyId): List<Record<PartyElement<E>>> = map { record(id, it) }
