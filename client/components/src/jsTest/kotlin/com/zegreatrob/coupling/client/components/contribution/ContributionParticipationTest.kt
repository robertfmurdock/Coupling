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
        val shared = stubContribution().copy(
            dateTime = localNoon(1),
            participantEmails = setOf(alex.email.uppercase(), "alias@example.com", otherAlex.email),
        )
        val solo = stubContribution().copy(dateTime = localNoon(1), participantEmails = setOf(alex.email))
    }) exercise {
        participationOverTime(listOf(shared, shared, solo), listOf(alex, otherAlex))
    } verify { result ->
        val day = result.days.single()
        assertEquals(
            mapOf("Alex (${alex.email})" to 2, "Alex (${otherAlex.email})" to 1),
            result.participants.associate { it.label to day.count(it) },
        )
    }

    @Test
    fun shareDividesByTheDaysParticipationsRatherThanContributions() = setup(object {
        val players = listOf(stubPlayer(), stubPlayer())
        val shared = stubContribution().copy(dateTime = localNoon(1), participantEmails = players.map { it.email }.toSet())
        val solo = stubContribution().copy(dateTime = localNoon(1), participantEmails = setOf(players.first().email))
    }) exercise {
        participationOverTime(listOf(shared, solo), players)
    } verify { result ->
        val day = result.days.single()
        val shares = players.map { player -> day.share(result.participants.single { it.id == "player-${player.id.value}" }) }
        assertEquals(listOf(200.0 / 3, 100.0 / 3), shares)
    }

    @Test
    fun interveningDaysHaveZeroCountsAndNoShare() = setup(object {
        val player = stubPlayer()
        val records = listOf(1, 3).map { stubContribution().copy(dateTime = localNoon(it), participantEmails = setOf(player.email)) }
    }) exercise {
        participationOverTime(records, listOf(player))
    } verify { result ->
        assertEquals((1..3).map { LocalDate(2026, 7, it) }, result.days.map { it.date })
        val gap = result.days[1]
        assertEquals(0, gap.count(result.participants.single()))
        assertNull(gap.share(result.participants.single()))
    }

    @Test
    fun unmatchedEmailsRemainDistinctParticipants() = setup(object {
        val guests = stubContribution().copy(
            dateTime = localNoon(1),
            participantEmails = setOf("guest@example.com", "visitor@example.com"),
        )
    }) exercise {
        participationOverTime(listOf(guests), emptyList())
    } verify { result ->
        val day = result.days.single()
        assertEquals(
            mapOf("guest@example.com" to 50.0, "visitor@example.com" to 50.0),
            result.participants.associate { it.label to day.share(it) },
        )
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
