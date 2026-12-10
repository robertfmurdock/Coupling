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

private class VisualizationContext(val sdk: ActionCannon<CouplingSdkDispatcher>, val browser: E2eBrowser, val party: PartyDetails) {
    val alex = defaultPlayer.copy(id = PlayerId("alex".toNotBlankString().getOrThrow()), name = "Alex", email = "alex@example.test")
    val otherAlex = defaultPlayer.copy(id = PlayerId("other-alex".toNotBlankString().getOrThrow()), name = "Alex", email = "other-alex@example.test")

    suspend fun open() {
        browser.goTo("/${party.id.value}/contributions/visualization")
        browser.waitForText("Visualization Style")
    }

    suspend fun selectAllStyles(): Pair<List<String>, Boolean> {
        val styles = browser.evaluate(visualizationStyles).toList()
        styles.forEach { browser.select("Visualization Style").selectOption(it) }
        return styles to browser.evaluate(visualizationStyleVisible)
    }
}

private val visualizationParty = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}.extend<VisualizationContext> { browser, test ->
    val sdk = sdk()
    sdk.withDisposableParty(PartyDetails(PartyId("contribution-visualization"), name = "Visualization Party")) { party ->
        test(VisualizationContext(sdk, browser, party))
    }
}

class ContributionVisualizationPageE2ETest {
    @Test
    fun allContributionsShowsAnEmptyStateWhenThereAreNoContributions() = visualizationParty {
        sdk.fire(SavePlayerCommand(party.id, alex))
        open()
    } exercise {
        browser.select("Visualization Style").selectOption("AllContributionsLineOverTime")
        waitUntil(5_000) { browser.evaluate(allContributionsEmptyState) != null }
        browser.evaluate(allContributionsEmptyState)
    } verify { message ->
        message.assertIsEqualTo("No contributions with time data available for this period.")
    }

    @Test
    fun contributionParticipationShowsSharedPercentagesAndDisclosesOmissions() = visualizationParty {
        val date = Clock.System.now()
        listOf(alex, otherAlex).forEach { sdk.fire(SavePlayerCommand(party.id, it)) }
        sdk.fire(
            SaveContributionCommand(
                party.id,
                listOf(
                    ContributionInput(ContributionId.new(), setOf(alex.email, otherAlex.email), dateTime = date),
                    ContributionInput(ContributionId.new(), setOf(alex.email), dateTime = date),
                    ContributionInput(ContributionId.new(), setOf(alex.email), integrationDateTime = date),
                    ContributionInput(ContributionId.new(), emptySet(), dateTime = date),
                ),
            ),
        )
        open()
        browser.select("Visualization Style").selectOption("Contribution participation")
        browser.button("Select All").click()
        browser.waitForText("Daily participation values")
        browser.element("details summary").click()
    } exercise {
        browser.select("Display as").selectOption("Percentage")
        waitUntil(5_000) { browser.evaluate(participationSnapshot).cells.toList().contains("66.67%") }
        browser.evaluate(participationSnapshot).let { listOf(it.headers.toList(), it.cells.toList(), it.omissions.toList()) }
    } verify { view ->
        view.assertIsEqualTo(
            listOf(
                listOf("Date", "Alex (${alex.email})", "Alex (${otherAlex.email})"),
                listOf("66.67%", "33.33%"),
                listOf("Records without a contribution date omitted: 1.", "Records without participants omitted: 1."),
            ),
        )
    }

    @Test
    fun willShowRelatedPlayersEvenWhenDeleted() = visualizationParty {
        listOf(alex, otherAlex).forEach { sdk.fire(SavePlayerCommand(party.id, it)) }
        sdk.fire(DeletePlayerCommand(party.id, otherAlex.id))
        sdk.fire(
            SaveContributionCommand(
                party.id,
                listOf(
                    ContributionInput(
                        ContributionId.new(),
                        setOf(alex.email, otherAlex.email),
                        dateTime = Clock.System.now(),
                    ),
                ),
            ),
        )
    } exercise {
        open()
        waitUntil(5_000) { browser.evaluate(visualizationPlayerIds).size >= 2 }
        browser.evaluate(visualizationPlayerIds).toList().sorted()
    } verify { ids ->
        ids.assertIsEqualTo(listOf(alex.id.value.toString(), otherAlex.id.value.toString()).sorted())
    }

    @Test
    fun noDataCanSelectAllVisualizationStylesWithoutBrowserErrors() = visualizationParty {
        sdk.fire(SavePlayerCommand(party.id, alex))
        open()
    } exercise {
        selectAllStyles()
    } verify { (styles, visible) ->
        (styles.isNotEmpty()).assertIsEqualTo(true)
        visible.assertIsEqualTo(true)
    }

    @Test
    fun oneContributionWithNullsCanSelectAllVisualizationStylesWithoutBrowserErrors() = visualizationParty {
        sdk.fire(SavePlayerCommand(party.id, alex))
        sdk.fire(SaveContributionCommand(party.id, listOf(ContributionInput(ContributionId.new(), setOf(alex.email)))))
        open()
        browser.select("Time Window").selectOption("All")
        browser.element("[data-player-id=\"${alex.id.value}\"]").click()
    } exercise {
        selectAllStyles()
    } verify { (styles, visible) ->
        (styles.isNotEmpty()).assertIsEqualTo(true)
        visible.assertIsEqualTo(true)
    }
}

private val allContributionsEmptyState: () -> String? = js(
    """(function() {
        const element = Array.from(document.querySelectorAll('*')).find(element =>
            element.children.length === 0 && element.getClientRects().length > 0 &&
            element.textContent.trim() === 'No contributions with time data available for this period.');
        return element ? element.textContent.trim() : null;
    })""",
)

private external interface ParticipationSnapshot {
    val headers: Array<String>
    val cells: Array<String>
    val omissions: Array<String>
}

private val participationSnapshot: () -> ParticipationSnapshot = js(
    """(function() {
        const table = Array.from(document.querySelectorAll('table')).find(item => {
            const caption = item.querySelector('caption');
            return caption && caption.textContent.trim() === 'Share of recorded participations';
        });
        const text = element => element.innerText.replace(/\s+/g, ' ').trim();
        return {
            headers: table ? Array.from(table.querySelectorAll('thead th')).map(text) : [],
            cells: table ? Array.from(table.querySelectorAll('tbody td')).map(text) : [],
            omissions: Array.from(document.querySelectorAll('p')).map(text).filter(value =>
                value.startsWith('Records without a contribution date omitted:') ||
                value.startsWith('Records without participants omitted:')),
        };
    })""",
)

private val visualizationPlayerIds: () -> Array<String> = js(
    """(function() { return Array.from(document.querySelectorAll('[data-player-id]'))
        .map(card => card.getAttribute('data-player-id')); })""",
)

private val visualizationStyles: () -> Array<String> = js(
    """(function() {
        const label = Array.from(document.querySelectorAll('label')).find(item => item.textContent.includes('Visualization Style'));
        const select = label && (label.querySelector('select') || document.getElementById(label.htmlFor));
        return select ? Array.from(select.options).map(option => option.label) : [];
    })""",
)

private val visualizationStyleVisible: () -> Boolean = js(
    """(function() {
        const label = Array.from(document.querySelectorAll('label')).find(item => item.textContent.includes('Visualization Style'));
        const select = label && (label.querySelector('select') || document.getElementById(label.htmlFor));
        return !!select && select.getClientRects().length > 0 && getComputedStyle(select).visibility !== 'hidden';
    })""",
)
