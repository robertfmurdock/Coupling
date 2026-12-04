package com.zegreatrob.coupling.client.components.contribution

import com.zegreatrob.coupling.stubmodel.stubContribution
import com.zegreatrob.coupling.stubmodel.stubPlayer
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.testinglibrary.react.RoleOptions
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.render
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.screen
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.within
import com.zegreatrob.wrapper.testinglibrary.userevent.UserEvent
import kotlin.test.Test
import kotlin.test.assertEquals

class ContributionParticipationViewTest {

    @Test
    fun switchingToPercentageShowsSharesForTheSamePeopleAndDates() = asyncSetup(object {
        val alex = stubPlayer().copy(name = "Alex")
        val sam = stubPlayer().copy(name = "Sam")
        val shared = stubContribution().copy(dateTime = localNoon(1), participantEmails = setOf(alex.email, sam.email))
        val solo = stubContribution().copy(dateTime = localNoon(1), participantEmails = setOf(alex.email))
        val actor = UserEvent.setup()
    }) {
        render { ContributionParticipationView(listOf(shared, solo), listOf(alex, sam)) }
        actor.click(screen.getByText("Daily participation values"))
        val countTable = screen.getByRole("table", RoleOptions("Recorded participations"))
        assertEquals(listOf("2", "1"), within(countTable).getAllByRole("cell", RoleOptions()).map { it.textContent })
    } exercise {
        actor.selectOptions(screen.getByRole("combobox", RoleOptions("Display as")), "Share")
    } verify {
        val shareTable = within(screen.getByRole("table", RoleOptions("Share of recorded participations")))
        assertEquals(listOf("Date", "Alex", "Sam"), shareTable.getAllByRole("columnheader", RoleOptions()).map { it.textContent })
        assertEquals("2026-07-01", shareTable.getByRole("rowheader", RoleOptions()).textContent)
        assertEquals(listOf("66.67%", "33.33%"), shareTable.getAllByRole("cell", RoleOptions()).map { it.textContent })
    }

    @Test
    fun duplicateNamesHaveSeparateQualifiersInTheLegendAndTable() = asyncSetup(object {
        val players = listOf(stubPlayer().copy(name = "Alex"), stubPlayer().copy(name = "Alex"))
        val shared = stubContribution().copy(dateTime = localNoon(1), participantEmails = players.map { it.email }.toSet())
        val actor = UserEvent.setup()
    }) {
        render { ContributionParticipationView(listOf(shared), players) }
    } exercise {
        actor.click(screen.getByText("Daily participation values"))
    } verify {
        val legend = within(screen.getByRole("list", RoleOptions("Participant legend")))
        val table = within(screen.getByRole("table", RoleOptions("Recorded participations")))
        players.forEach { player ->
            val qualifier = "(${player.email})"
            legend.getByText(qualifier)
            val header = within(table.getByRole("columnheader", RoleOptions("Alex $qualifier")))
            header.getByText("Alex")
            header.getByText(qualifier)
        }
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
