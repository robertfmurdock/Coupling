package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.pairassignmentdocument.SavePairAssignmentsCommand
import com.zegreatrob.coupling.action.pairassignmentdocument.fire
import com.zegreatrob.coupling.model.map
import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSet
import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSetId
import com.zegreatrob.coupling.model.pairassignmentdocument.pairOf
import com.zegreatrob.coupling.model.pairassignmentdocument.withPins
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.defaultPlayer
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncTestTemplate
import kotlinx.coroutines.await
import kotools.types.collection.notEmptyListOf
import kotlin.test.Test
import kotlin.time.Clock

private class HistoryContext(val browser: E2eBrowser, val party: PartyDetails, val assignments: List<PairingSet>)

private val historyWithTwoAssignments = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}.extend<HistoryContext> { browser, test ->
    val sdk = sdk()
    sdk.withDisposableParty(PartyDetails(PartyId("history"), name = "History Party")) { party ->
        val assignments = listOf("Ollie" to "Speedy", "Arthur" to "Garth").map { (first, second) ->
            PairingSet(
                PairingSetId.new(),
                Clock.System.now(),
                notEmptyListOf(pairOf(defaultPlayer.copy(name = first), defaultPlayer.copy(name = second)))
                    .map { it.withPins(emptySet()) },
            )
        }
        assignments.forEach { sdk.fire(SavePairAssignmentsCommand(party.id, it)) }
        test(HistoryContext(browser, party, assignments))
    }
}

class HistoryPageE2ETest {
    @Test
    fun showsRecentPairings() = historyWithTwoAssignments() exercise {
        browser.goTo("/${party.id.value}/history")
        waitUntil(10_000) { browser.evaluate(historyIds).size == 2 }
        browser.evaluate(historyIds).toList().sorted()
    } verify { ids ->
        ids.assertIsEqualTo(assignments.map { it.id.value.toString() }.sorted())
    }

    @Test
    fun pairingCanBeDeleted() = historyWithTwoAssignments {
        browser.goTo("/${party.id.value}/history")
        waitUntil(10_000) { browser.evaluate(historyIds).size == 2 }
    } exercise {
        val id = assignments.first().id.value.toString()
        val navigation = browser.navigateBy { browser.element("[data-pair-assignments-id='$id'] button").click() }
        waitUntil(10_000) { browser.evaluate(historyIds).size == 1 }
        navigation.dialogs to browser.evaluate(historyIds).toList()
    } verify { (dialogs, ids) ->
        (dialogs to ids).assertIsEqualTo(
            listOf("Are you sure you want to delete these pair assignments?") to
                listOf(assignments.last().id.value.toString()),
        )
    }
}

private val historyIds: () -> Array<String> = js(
    """(function() {
        return Array.from(document.querySelectorAll('[data-pair-assignments-id]'))
            .map(row => row.getAttribute('data-pair-assignments-id'));
    })""",
)
