package com.zegreatrob.coupling.cli.party

import com.github.ajalt.clikt.command.test
import com.github.ajalt.clikt.core.context
import com.github.ajalt.clikt.core.obj
import com.zegreatrob.coupling.action.VoidResult
import com.zegreatrob.coupling.action.party.SaveContributionCommand
import com.zegreatrob.coupling.action.party.SaveContributionCommandWrapper
import com.zegreatrob.coupling.model.ContributionId
import com.zegreatrob.coupling.model.ContributionInput
import com.zegreatrob.coupling.sdk.CouplingSdkDispatcher
import com.zegreatrob.coupling.stubmodel.stubPartyId
import com.zegreatrob.coupling.stubmodel.uuidString
import com.zegreatrob.coupling.testaction.StubCannon
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.ScopeMint
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.tools.digger.json.toJsonString
import com.zegreatrob.tools.digger.model.Contribution
import kotools.types.text.toNotBlankString
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.uuid.Uuid

class SaveContributionCLITest {

    @Test
    fun preservesDiggerStoryIdsForExport() = asyncSetup(object {
        val source = Contribution(
            lastCommit = "last",
            firstCommit = "first",
            authors = listOf("alice@example.com"),
            dateTime = Clock.System.now(),
            ease = 7,
            storyIds = listOf("CPL-117", "team, issue", "CPL-117"),
            semver = null,
            label = null,
            firstCommitDateTime = null,
            tagDateTime = null,
            tagName = null,
            commitCount = 1,
        )
    }) exercise {
        source.contributionInput(cycleTime = null, link = null, label = null)
    } verify { input ->
        input.storyIds.assertIsEqualTo(source.storyIds)
    }

    @Test
    fun canOverrideFields() = asyncSetup(object : ScopeMint() {
        val sourceContribution = Contribution(
            lastCommit = "${Uuid.random()}",
            firstCommit = "${Uuid.random()}",
            authors = listOf("${Uuid.random()}"),
            dateTime = Clock.System.now(),
            ease = 7,
            storyIds = listOf("${Uuid.random()}"),
            semver = "${Uuid.random()}",
            label = "${Uuid.random()}",
            firstCommitDateTime = (Clock.System.now() - 20.minutes),
            tagDateTime = (Clock.System.now() - 15.minutes),
            tagName = "${Uuid.random()}",
            commitCount = 134,
        )
        val partyId = stubPartyId()
        val receivedActions = mutableListOf<Any?>()
        val cannon = StubCannon<CouplingSdkDispatcher>(receivedActions)
            .also { it.givenAny(SaveContributionCommandWrapper::class, VoidResult.Accepted) }
        val command = SaveContribution(cannon, Clock.System)
            .context { obj = ContributionContext(partyId, "local") }
        val labelOverride = uuidString()
        val linkOverride = uuidString()
        val expectedCycleTime = 127.minutes
    }) exercise {
        command.test("--label $labelOverride --link $linkOverride --cycle-time \"$expectedCycleTime\" --input-json \'${sourceContribution.toJsonString()}\'")
    } verify { result ->
        result.statusCode.assertIsEqualTo(0, result.stderr)
        receivedActions.firstOrNull()
            .assertIsEqualTo(
                SaveContributionCommand(
                    partyId = partyId,
                    contributionList = listOf(
                        ContributionInput(
                            contributionId = ContributionId(
                                sourceContribution.firstCommit.toNotBlankString().getOrThrow(),
                            ),
                            participantEmails = sourceContribution.authors.toSet(),
                            hash = sourceContribution.lastCommit,
                            dateTime = sourceContribution.dateTime,
                            ease = sourceContribution.ease,
                            story = sourceContribution.storyIds.joinToString(", "),
                            storyIds = sourceContribution.storyIds,
                            link = linkOverride,
                            semver = sourceContribution.semver,
                            label = labelOverride,
                            firstCommit = sourceContribution.firstCommit,
                            firstCommitDateTime = sourceContribution.firstCommitDateTime,
                            cycleTime = expectedCycleTime,
                            commitCount = sourceContribution.commitCount,
                            integrationDateTime = sourceContribution.tagDateTime,
                            name = sourceContribution.tagName,
                        ),
                    ),
                ),
            )
    }

    @Test
    fun whenNoTagDateTimeCanUseCommitTimeRangeAsCycleTimeUntilNow() = asyncSetup(object : ScopeMint() {
        val now = Clock.System.now()
        val expectedCycleTime = 20.minutes
        val dateTime = now.minus(5.minutes)
        val firstCommitDateTime = now - expectedCycleTime
        val sourceContribution = Contribution(
            lastCommit = "${Uuid.random()}",
            firstCommit = "${Uuid.random()}",
            authors = listOf("${Uuid.random()}"),
            dateTime = dateTime,
            ease = 7,
            storyIds = listOf("${Uuid.random()}"),
            semver = "${Uuid.random()}",
            label = "${Uuid.random()}",
            firstCommitDateTime = firstCommitDateTime,
            tagName = "${Uuid.random()}",
            tagDateTime = null,
            commitCount = 3214,
        )
        val partyId = stubPartyId()
        val receivedActions = mutableListOf<Any?>()
        val cannon = StubCannon<CouplingSdkDispatcher>(receivedActions)
            .also { it.givenAny(SaveContributionCommandWrapper::class, VoidResult.Accepted) }
        val command = SaveContribution(
            cannon,
            object : Clock {
                override fun now(): Instant = now
            },
        )
            .context { obj = ContributionContext(partyId, "local") }
    }) exercise {
        command.test("--cycle-time-from-first-commit --input-json \'${sourceContribution.toJsonString()}\'")
    } verify { result ->
        result.statusCode.assertIsEqualTo(0, result.stderr)
        receivedActions.firstOrNull()
            ?.let { it as? SaveContributionCommand }
            ?.contributionList
            ?.firstOrNull()
            ?.cycleTime
            .assertIsEqualTo(expectedCycleTime)
    }

    @Test
    fun whenTagDateTimeCanUseCommitTimeRangeAsCycleTimeUntilTagDateTime() = asyncSetup(object : ScopeMint() {
        val expectedCycleTime = 20.minutes
        val dateTime = Clock.System.now().minus(5.minutes)
        val tagDateTime = dateTime.minus(2.minutes)
        val firstCommitDateTime = tagDateTime - expectedCycleTime
        val sourceContribution = Contribution(
            lastCommit = "${Uuid.random()}",
            firstCommit = "${Uuid.random()}",
            authors = listOf("${Uuid.random()}"),
            dateTime = dateTime,
            ease = 7,
            storyIds = listOf("${Uuid.random()}"),
            semver = "${Uuid.random()}",
            label = "${Uuid.random()}",
            firstCommitDateTime = firstCommitDateTime,
            tagName = "${Uuid.random()}",
            tagDateTime = tagDateTime,
            commitCount = 3214,
        )
        val partyId = stubPartyId()
        val receivedActions = mutableListOf<Any?>()
        val cannon = StubCannon<CouplingSdkDispatcher>(receivedActions)
            .also { it.givenAny(SaveContributionCommandWrapper::class, VoidResult.Accepted) }
        val command = SaveContribution(cannon, Clock.System)
            .context { obj = ContributionContext(partyId, "local") }
    }) exercise {
        command.test("--cycle-time-from-first-commit --input-json \'${sourceContribution.toJsonString()}\'")
    } verify { result ->
        result.statusCode.assertIsEqualTo(0, result.stderr)
        receivedActions.firstOrNull()
            ?.let { it as? SaveContributionCommand }
            ?.contributionList
            ?.firstOrNull()
            ?.cycleTime
            .assertIsEqualTo(expectedCycleTime)
    }

    @Test
    fun usingCommitTimeRangeAsCycleTimeWillWarnWhenOneIsMissing() = asyncSetup(object : ScopeMint() {
        val sourceContribution = Contribution(
            lastCommit = "${Uuid.random()}",
            firstCommit = "${Uuid.random()}",
            authors = listOf("${Uuid.random()}"),
            dateTime = Clock.System.now(),
            ease = 7,
            storyIds = listOf("${Uuid.random()}"),
            semver = "${Uuid.random()}",
            label = "${Uuid.random()}",
            firstCommitDateTime = null,
            tagDateTime = Clock.System.now().plus(43.minutes),
            tagName = "Bill",
            commitCount = 654,
        )
        val partyId = stubPartyId()
        val receivedActions = mutableListOf<Any?>()
        val cannon = StubCannon<CouplingSdkDispatcher>(receivedActions)
            .also { it.givenAny(SaveContributionCommandWrapper::class, VoidResult.Accepted) }
        val command = SaveContribution(cannon, Clock.System)
            .context { obj = ContributionContext(partyId, "local") }
    }) exercise {
        command.test("--cycle-time-from-first-commit --input-json \'${sourceContribution.toJsonString()}\'")
    } verify { result ->
        result.statusCode.assertIsEqualTo(0, result.stderr)
        result.stdout.assertIsEqualTo("Warning: could not calculate cycle time from missing firstCommitDateTime\n")
        receivedActions.firstOrNull()
            ?.let { it as? SaveContributionCommand }
            ?.contributionList
            ?.firstOrNull()
            ?.cycleTime
            .assertIsEqualTo(null)
    }
}
