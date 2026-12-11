package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.party.SaveContributionCommand
import com.zegreatrob.coupling.action.party.fire
import com.zegreatrob.coupling.action.player.DeletePlayerCommand
import com.zegreatrob.coupling.action.player.SavePlayerCommand
import com.zegreatrob.coupling.action.player.fire
import com.zegreatrob.coupling.e2e.test.CouplingLogin.sdk
import com.zegreatrob.coupling.model.ContributionId
import com.zegreatrob.coupling.model.ContributionInput
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer
import com.zegreatrob.coupling.sdk.CouplingSdkDispatcher
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.action.ActionCannon
import com.zegreatrob.testmints.async.asyncTestTemplate
import kotlinx.coroutines.await
import kotools.types.text.toNotBlankString
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private class OverviewContext(val sdk: ActionCannon<CouplingSdkDispatcher>, val browser: E2eBrowser, val party: PartyDetails) {
    val active = defaultPlayer.copy(id = PlayerId("active".toNotBlankString().getOrThrow()), name = "Active Person", email = "active@example.test")
    val retired = defaultPlayer.copy(id = PlayerId("retired".toNotBlankString().getOrThrow()), name = "Retired Person", email = "retired@example.test")

    suspend fun open() {
        browser.goTo("/${party.id.value}/contributions")
        browser.waitForText("Contribution summary")
    }
}

private val overviewParty = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}.extend<OverviewContext> { browser, test ->
    val sdk = sdk()
    sdk.withDisposableParty(PartyDetails(PartyId("contribution-overview"), name = "Contribution Overview Party")) { party ->
        test(OverviewContext(sdk, browser, party))
    }
}

class ContributionOverviewPageE2ETest {
    @Test
    fun whenThereAreNoContributionsWillShowSetup() = overviewParty() exercise {
        open()
        browser.waitForText("Want to get started with Contributions?")
        browser.evaluate(overviewSummary).toView()
    } verify { summary ->
        summary.assertIsEqualTo(
            OverviewSummary(recentContributions = "0", withCycleTime = "0", medianCycleTime = "Unavailable", contributors = "0"),
        )
    }

    @Test
    fun summarizesOnlyLatestFiveContributionsAndCountsEachContributorOnce() = overviewParty {
        val contributions = (0..5).map { index ->
            val date = Instant.parse("2026-11-19T12:0$index:00Z")
            ContributionInput(
                ContributionId.new(),
                when (index) {
                    0 -> setOf("older@example.invalid")
                    1 -> setOf("alex@example.invalid", "sam@example.invalid")
                    else -> setOf("alex@example.invalid")
                },
                name = "Change $index",
                dateTime = date,
                integrationDateTime = date,
                cycleTime = when (index) {
                    0 -> 1000.minutes
                    1 -> 10.minutes
                    2 -> 20.minutes
                    3 -> 30.minutes
                    else -> null
                },
            )
        }
        sdk.fire(SaveContributionCommand(party.id, contributions))
    } exercise {
        open()
        browser.waitForText("Most Recent 5 Contributions:")
        browser.evaluate(overviewSummary).toView()
    } verify { summary ->
        summary.assertIsEqualTo(
            OverviewSummary(recentContributions = "5", withCycleTime = "3", medianCycleTime = "20m", contributors = "2"),
        )
    }

    @Test
    fun whenThereAreContributionsWillShowRelatedPlayersEvenWhenDeleted() = overviewParty {
        listOf(active, retired).forEach { sdk.fire(SavePlayerCommand(party.id, it)) }
        sdk.fire(DeletePlayerCommand(party.id, retired.id))
        sdk.fire(
            SaveContributionCommand(
                party.id,
                listOf(
                    ContributionInput(
                        ContributionId.new(),
                        setOf(active.email, retired.email),
                        dateTime = Clock.System.now(),
                    ),
                ),
            ),
        )
    } exercise {
        open()
        browser.waitForText("Most Recent 1 Contributions:")
    } verify {
        browser.waitForText(active.name)
        browser.waitForText(retired.name)
        browser.evaluate(overviewPlayerNames).toList().sorted().assertIsEqualTo(listOf(active.name, retired.name).sorted())
    }
}

private data class OverviewSummary(
    val recentContributions: String?,
    val withCycleTime: String?,
    val medianCycleTime: String?,
    val contributors: String?,
)

private external interface OverviewSummarySnapshot {
    val recentContributions: String?
    val withCycleTime: String?
    val medianCycleTime: String?
    val contributors: String?
}

private fun OverviewSummarySnapshot.toView() = OverviewSummary(recentContributions, withCycleTime, medianCycleTime, contributors)

// Read the related label/value pairs together without separate browser calls for each metric.
private val overviewSummary: () -> OverviewSummarySnapshot = js(
    """(function() {
        const visible = element => element && element.getClientRects().length > 0 &&
            getComputedStyle(element).visibility !== 'hidden';
        const readValue = label => {
            const term = Array.from(document.querySelectorAll('dt')).find(item => item.textContent.trim() === label);
            const value = term && term.parentElement.querySelector('dd');
            return visible(term) && visible(value) ? value.innerText.trim() : null;
        };
        return {
            recentContributions: readValue('Recent contributions'),
            withCycleTime: readValue('With cycle time'),
            medianCycleTime: readValue('Median cycle time'),
            contributors: readValue('Contributors'),
        };
    })""",
)

// Read the complete scoped collection together, so extra participant cards also fail the assertion.
private val overviewPlayerNames: () -> Array<String> = js(
    """(function() {
        const header = Array.from(document.querySelectorAll('*')).find(element =>
            element.textContent.trim() === 'Most Recent 1 Contributions:' && element.children.length === 0);
        return header ? Array.from(header.parentElement.querySelectorAll('[data-player-id]'))
            .map(card => card.innerText.trim()) : [];
    })""",
)
