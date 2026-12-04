package com.zegreatrob.coupling.client.components.contribution

import com.zegreatrob.coupling.stubmodel.stubContribution
import com.zegreatrob.coupling.stubmodel.stubPlayer
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.testinglibrary.react.RoleOptions
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.render
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.screen
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.within
import com.zegreatrob.wrapper.testinglibrary.userevent.UserEvent
import kotlin.test.Test

class ContributionParticipationViewTest {

    @Test
    fun switchingToPercentageShowsSharesForTheSamePeopleAndDates() = asyncSetup(object {
        val alex = stubPlayer().copy(name = "Alex")
        val sam = stubPlayer().copy(name = "Sam")
        val shared = stubContribution().copy(dateTime = localNoon(1), participantEmails = setOf(alex.email, sam.email))
        val solo = stubContribution().copy(dateTime = localNoon(1), participantEmails = setOf(alex.email))
        val actor = UserEvent.setup()
        var countCells: List<String?> = emptyList()
    }) {
        render { ContributionParticipationView(listOf(shared, solo), listOf(alex, sam)) }
        actor.click(screen.getByText("Daily participation values"))
        countCells = within(screen.getByRole("table", RoleOptions("Recorded participations")))
            .getAllByRole("cell", RoleOptions())
            .map { it.textContent }
    } exercise {
        actor.selectOptions(screen.getByRole("combobox", RoleOptions("Display as")), "Share")
    } verify {
        countCells.assertIsEqualTo(listOf("2", "1"))
        val shareTable = within(screen.getByRole("table", RoleOptions("Share of recorded participations")))
        shareTable.getAllByRole("columnheader", RoleOptions())
            .map { it.textContent }
            .assertIsEqualTo(listOf("Date", "Alex", "Sam"))
        shareTable.getAllByRole("rowheader", RoleOptions())
            .map { it.textContent }
            .assertIsEqualTo(listOf("2026-07-01"))
        shareTable.getAllByRole("cell", RoleOptions())
            .map { it.textContent }
            .assertIsEqualTo(listOf("66.67%", "33.33%"))
    }

    @Test
    fun duplicateNamesAreQualifiedInTheLegendAndTable() = asyncSetup(object {
        val players = listOf(stubPlayer().copy(name = "Alex"), stubPlayer().copy(name = "Alex"))
        val shared = stubContribution().copy(dateTime = localNoon(1), participantEmails = players.map { it.email }.toSet())
        val actor = UserEvent.setup()
    }) {
        render { ContributionParticipationView(listOf(shared), players) }
    } exercise {
        actor.click(screen.getByText("Daily participation values"))
    } verify {
        val labels = players.map { "Alex (${it.email})" }.sorted()
        within(screen.getByRole("list", RoleOptions("Participant legend")))
            .getAllByRole("listitem", RoleOptions())
            .map { it.textContent }
            .assertIsEqualTo(labels)
        within(screen.getByRole("table", RoleOptions("Recorded participations")))
            .getAllByRole("columnheader", RoleOptions())
            .map { it.textContent }
            .assertIsEqualTo(listOf("Date") + labels)
    }

    @Test
    fun aRecordWithoutADateExplainsWhyTheChartIsEmpty() = asyncSetup(object {
        val undated = stubContribution().copy(dateTime = null)
    }) exercise {
        render { ContributionParticipationView(listOf(undated), emptyList()) }
    } verify {
        screen.getByText("No dated participations for these filters.")
        screen.getByText("Records without a contribution date omitted: 1.")
    }
}
