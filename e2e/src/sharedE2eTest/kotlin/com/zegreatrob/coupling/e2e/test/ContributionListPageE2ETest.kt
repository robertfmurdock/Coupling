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

private data class ContributionListContext(
    val sdk: ActionCannon<CouplingSdkDispatcher>,
    val browser: E2eBrowser,
    val party: PartyDetails,
) {
    val active = defaultPlayer.copy(id = PlayerId("active".toNotBlankString().getOrThrow()), name = "Active Person", email = "active@example.test")
    val retired = defaultPlayer.copy(id = PlayerId("retired".toNotBlankString().getOrThrow()), name = "Retired Person", email = "retired@example.test")
}

private val contributionListParty = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}.extend<ContributionListContext> { browser, test ->
    val sdk = sdk()
    sdk.withDisposableParty(PartyDetails(PartyId("contribution-list"), name = "Contribution List Party")) { party ->
        test(ContributionListContext(sdk, browser, party))
    }
}

class ContributionListPageE2ETest {
    @Test
    fun willShowRelatedPlayersEvenWhenDeleted() = contributionListParty {
        listOf(active, retired).forEach { sdk.fire(SavePlayerCommand(party.id, it)) }
        sdk.fire(DeletePlayerCommand(party.id, retired.id))
        sdk.fire(
            SaveContributionCommand(
                party.id,
                listOf(ContributionInput(ContributionId.new(), setOf(active.email, retired.email), dateTime = Clock.System.now())),
            ),
        )
    } exercise {
        browser.goTo("/${party.id.value}/contributions/list")
        browser.waitForText("Contributions for the last Week:")
    } verify {
        browser.waitForText(active.name)
        browser.waitForText(retired.name)
        browser.evaluate(contributionPlayerNames).toList().sorted().assertIsEqualTo(listOf(active.name, retired.name).sorted())
    }
}

// Read the complete scoped collection together, so extra participant cards also fail the assertion.
private val contributionPlayerNames: () -> Array<String> = js(
    """(function() {
        const header = Array.from(document.querySelectorAll('*')).find(element =>
            element.textContent.trim() === 'Contributions for the last Week:' && element.children.length === 0);
        return header ? Array.from(header.parentElement.querySelectorAll('[data-player-id]'))
            .map(card => card.innerText.trim()) : [];
    })""",
)
