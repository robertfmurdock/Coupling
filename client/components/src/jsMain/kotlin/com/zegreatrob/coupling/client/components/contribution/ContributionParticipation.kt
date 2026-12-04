package com.zegreatrob.coupling.client.components.contribution

import com.zegreatrob.coupling.client.components.graphing.external.d3.scale.chromatic.schemeCategory10
import com.zegreatrob.coupling.client.components.graphing.external.d3.scale.scaleOrdinal
import com.zegreatrob.coupling.model.Contribution
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.coupling.model.player.displayName
import com.zegreatrob.coupling.model.player.matches
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

internal data class ParticipationSeries(val id: String, val name: String, val qualifier: String? = null) {
    val label: String get() = qualifier?.let { "$name ($it)" } ?: name
}

internal data class ParticipationDay(val date: LocalDate, private val counts: Map<ParticipationSeries, Int>) {
    private val total = counts.values.sum()

    fun count(series: ParticipationSeries): Int = counts[series] ?: 0

    fun share(series: ParticipationSeries): Double? = if (total == 0) null else count(series) * 100.0 / total
}

internal data class ParticipationHistory(
    val participants: List<ParticipationSeries>,
    val days: List<ParticipationDay>,
    val missingDates: Int,
    val missingParticipants: Int,
)

internal fun participationOverTime(contributions: List<Contribution>, players: List<Player>): ParticipationHistory {
    val distinct = contributions.distinctBy(Contribution::id)
    val playersByName = players.distinctBy(Player::id).groupBy(Player::displayName)
    val seriesByEmail = distinct.flatMap(Contribution::participantEmails).map(String::lowercase).distinct()
        .associateWith { email ->
            val player = players.firstOrNull { it.matches(email) }
            if (player == null) {
                ParticipationSeries("email-$email", email)
            } else {
                val sameName = playersByName.getValue(player.displayName)
                val qualifier = if (
                    player.email.isBlank() ||
                    sameName.count { it.email.equals(player.email, ignoreCase = true) } > 1
                ) {
                    player.id.value.toString()
                } else {
                    player.email
                }
                ParticipationSeries(player.participationSeriesId(), player.displayName, qualifier.takeIf { sameName.size > 1 })
            }
        }
    val countsByDate = distinct.filter { it.participantEmails.isNotEmpty() }
        .groupBy(contributionsByDate)
        .filterKeys { it != null }
        .mapKeys { (date, _) -> requireNotNull(date) }
        .mapValues { (_, records) ->
            records.flatMap { record ->
                record.participantEmails.map { seriesByEmail.getValue(it.lowercase()) }.distinct()
            }.groupingBy { it }.eachCount()
        }
    val lastDay = countsByDate.keys.maxOrNull()
    val days = if (lastDay == null) {
        emptyList()
    } else {
        generateSequence(countsByDate.keys.minOrNull()) { day -> day.plus(1, DateTimeUnit.DAY) }
            .takeWhile { it <= lastDay }
            .map { ParticipationDay(it, countsByDate[it].orEmpty()) }
            .toList()
    }
    return ParticipationHistory(
        participants = countsByDate.values.flatMap { it.keys }.distinct()
            .sortedWith(compareBy(ParticipationSeries::label, ParticipationSeries::id)),
        days = days,
        missingDates = distinct.count { it.dateTime == null },
        missingParticipants = distinct.count { it.participantEmails.isEmpty() },
    )
}

private fun Player.participationSeriesId() = "player-${id.value}"

internal fun participationColors(players: List<Player>, participants: List<ParticipationSeries>): Map<ParticipationSeries, String> {
    val rosterIds = players.sortedBy { it.id.value.toString() }.map { it.participationSeriesId() }.distinct()
    val otherIds = participants.map(ParticipationSeries::id).filterNot(rosterIds::contains).sorted()
    val scale = scaleOrdinal().domain((rosterIds + otherIds).toTypedArray()).range(schemeCategory10)
    return participants.associateWith { scale(it.id).unsafeCast<String>() }
}
