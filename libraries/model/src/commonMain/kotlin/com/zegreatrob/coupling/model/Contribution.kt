package com.zegreatrob.coupling.model

import com.zegreatrob.coupling.model.party.PartyId
import kotlin.time.Duration
import kotlin.time.Instant

data class Contribution(
    val id: ContributionId,
    val createdAt: Instant,
    val dateTime: Instant?,
    val hash: String?,
    val firstCommit: String?,
    val firstCommitDateTime: Instant?,
    val ease: Int?,
    val link: String?,
    val participantEmails: Set<String>,
    val label: String?,
    val semver: String?,
    val integrationDateTime: Instant?,
    val cycleTime: Duration?,
    val commitCount: Int?,
    val name: String?,
    val storyIds: List<String> = emptyList(),
)

data class ContributionInput(
    val contributionId: ContributionId,
    val participantEmails: Set<String>,
    val hash: String? = null,
    val dateTime: Instant? = null,
    val ease: Int? = null,
    val link: String? = null,
    val semver: String? = null,
    val label: String? = null,
    val firstCommit: String? = null,
    val firstCommitDateTime: Instant? = null,
    val integrationDateTime: Instant? = null,
    val cycleTime: Duration? = null,
    val commitCount: Int? = null,
    val name: String? = null,
    val storyIds: List<String> = emptyList(),
)

data class ContributionQueryParams(
    val partyId: PartyId,
    val window: Duration? = null,
    val limit: Int? = null,
    val hash: String? = null,
)

fun Contribution.distinctStoryIds(): List<String> = storyIds.filter(String::isNotBlank).distinct()
