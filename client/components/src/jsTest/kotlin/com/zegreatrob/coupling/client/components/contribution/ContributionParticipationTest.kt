package com.zegreatrob.coupling.client.components.contribution

import com.zegreatrob.coupling.client.components.graphing.external.d3.scale.chromatic.schemeCategory10
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.coupling.model.player.displayName
import com.zegreatrob.coupling.stubmodel.stubContribution
import com.zegreatrob.coupling.stubmodel.stubPlayer
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.setup
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.time.Instant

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
        result.days.assertIsEqualTo(
            listOf(
                ParticipationDay(
                    LocalDate(2026, 7, 1),
                    mapOf(alex.series(alex.email) to 2, otherAlex.series(otherAlex.email) to 1),
                ),
            ),
        )
    }

    @Test
    fun duplicateNameWithoutAPrimaryEmailIsQualifiedByPlayerId() = setup(object {
        val aliasOnly = stubPlayer().copy(name = "Alex", email = "", additionalEmails = setOf("alias@example.com"))
        val otherAlex = stubPlayer().copy(name = "Alex")
        val shared = stubContribution().copy(
            dateTime = localNoon(1),
            participantEmails = setOf("alias@example.com", otherAlex.email),
        )
    }) exercise {
        participationOverTime(listOf(shared), listOf(aliasOnly, otherAlex))
    } verify { result ->
        result.participants.toSet()
            .assertIsEqualTo(setOf(aliasOnly.series(aliasOnly.id.value.toString()), otherAlex.series(otherAlex.email)))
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
        players.map { player -> day.share(player.series()) }
            .assertIsEqualTo(listOf(200.0 / 3, 100.0 / 3))
    }

    @Test
    fun interveningDaysHaveZeroCountsAndNoShare() = setup(object {
        val player = stubPlayer()
        val records = listOf(1, 3).map { stubContribution().copy(dateTime = localNoon(it), participantEmails = setOf(player.email)) }
    }) exercise {
        participationOverTime(records, listOf(player))
    } verify { result ->
        result.days.map { Triple(it.date, it.count(player.series()), it.share(player.series())) }
            .assertIsEqualTo(
                listOf(
                    Triple(LocalDate(2026, 7, 1), 1, 100.0),
                    Triple(LocalDate(2026, 7, 2), 0, null),
                    Triple(LocalDate(2026, 7, 3), 1, 100.0),
                ),
            )
    }

    @Test
    fun contributionsOnEitherSideOfLocalMidnightAppearOnDifferentDays() = setup(object {
        val player = stubPlayer()
        val records = listOf("2026-07-02T03:59:00Z", "2026-07-02T04:01:00Z").map {
            stubContribution().copy(dateTime = Instant.parse(it), participantEmails = setOf(player.email))
        }
    }) exercise {
        val environment: dynamic = js("process.env")
        val previousTimeZone = environment.TZ
        environment.TZ = "America/Detroit"
        try {
            participationOverTime(records, listOf(player))
        } finally {
            if (previousTimeZone == null) {
                js("delete process.env.TZ")
            } else {
                environment.TZ = previousTimeZone
            }
        }
    } verify { result ->
        result.days.map { it.date to it.count(player.series()) }
            .assertIsEqualTo(listOf(LocalDate(2026, 7, 1) to 1, LocalDate(2026, 7, 2) to 1))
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
        result.days.assertIsEqualTo(
            listOf(
                ParticipationDay(
                    LocalDate(2026, 7, 1),
                    mapOf(
                        ParticipationSeries("email-guest@example.com", "guest@example.com") to 1,
                        ParticipationSeries("email-visitor@example.com", "visitor@example.com") to 1,
                    ),
                ),
            ),
        )
    }

    @Test
    fun seriesKeepTheirRosterPaletteColorWhenFiltersHideOthers() = setup(object {
        val players = List(3) { stubPlayer() }
        val roster = players.sortedBy { it.id.value.toString() }
        val guest = ParticipationSeries("email-guest@example.com", "guest@example.com")
    }) exercise {
        participationColors(players, listOf(roster[2].series(), guest))
    } verify { result ->
        result.assertIsEqualTo(
            mapOf(roster[2].series() to schemeCategory10[2], guest to schemeCategory10[3]),
        )
    }

    @Test
    fun omittedRecordsAreDisclosedWithoutContributingDays() = setup(object {
        val missingDate = stubContribution().copy(dateTime = null)
        val missingParticipants = stubContribution().copy(dateTime = localNoon(3), participantEmails = emptySet())
    }) exercise {
        participationOverTime(listOf(missingDate, missingDate, missingParticipants), emptyList())
    } verify { result ->
        result.assertIsEqualTo(
            ParticipationHistory(participants = emptyList(), days = emptyList(), missingDates = 1, missingParticipants = 1),
        )
    }
}

private fun Player.series(qualifier: String? = null) = ParticipationSeries("player-${id.value}", displayName, qualifier)

internal fun localNoon(day: Int) = LocalDate(2026, 7, day).atTime(12, 0).toInstant(TimeZone.currentSystemDefault())
