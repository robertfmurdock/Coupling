package com.zegreatrob.coupling.client.components.contribution

import com.zegreatrob.coupling.stubmodel.stubContribution
import com.zegreatrob.coupling.stubmodel.stubPlayer
import com.zegreatrob.testmints.setup
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ContributionParticipationTest {

    @Test
    fun sharedRecordsCountOncePerResolvedParticipant() = setup(object {
        val alex = stubPlayer().copy(name = "Alex", additionalEmails = setOf("alias@example.com"))
        val otherAlex = stubPlayer().copy(name = "Alex")
        val players = listOf(alex, otherAlex)
        val shared = stubContribution().copy(
            dateTime = localNoon(1),
            participantEmails = setOf(alex.email.uppercase(), "alias@example.com", otherAlex.email),
        )
        val solo = stubContribution().copy(dateTime = localNoon(1), participantEmails = setOf(alex.email))
        val later = stubContribution().copy(
            dateTime = localNoon(3),
            participantEmails = setOf("guest@example.com", "visitor@example.com"),
        )
    }) exercise {
        participationOverTime(listOf(shared, shared, solo, later), players)
    } verify { result ->
        val (first, gap, last) = result.days
        val alexSeries = result.participants.single { it.label == "Alex (${alex.email})" }
        val otherSeries = result.participants.single { it.label == "Alex (${otherAlex.email})" }
        assertEquals(2, first.count(alexSeries))
        assertEquals(1, first.count(otherSeries))
        assertEquals(200.0 / 3, first.share(alexSeries)!!, 0.00001)
        assertEquals(100.0 / 3, first.share(otherSeries)!!, 0.00001)
        assertEquals(LocalDate(2026, 7, 2), gap.date)
        assertEquals(0, gap.count(alexSeries))
        assertNull(gap.share(alexSeries))
        val guests = result.participants.filter { it.label in setOf("guest@example.com", "visitor@example.com") }
        assertEquals(2, guests.size)
        assertEquals(listOf(50.0, 50.0), guests.map(last::share))
    }

    @Test
    fun omittedRecordsAreDisclosedWithoutContributingDays() = setup(object {
        val missingDate = stubContribution().copy(dateTime = null)
        val missingParticipants = stubContribution().copy(dateTime = localNoon(3), participantEmails = emptySet())
    }) exercise {
        participationOverTime(listOf(missingDate, missingDate, missingParticipants), emptyList())
    } verify { result ->
        assertEquals(1, result.missingDates)
        assertEquals(1, result.missingParticipants)
        assertEquals(emptyList(), result.days)
        assertEquals(emptyList(), result.participants)
    }
}

internal fun localNoon(day: Int) = LocalDate(2026, 7, day).atTime(12, 0).toInstant(TimeZone.currentSystemDefault())
