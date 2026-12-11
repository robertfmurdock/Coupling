package com.zegreatrob.coupling.client.components.stats

import com.zegreatrob.coupling.model.pairassignmentdocument.CouplingPair
import com.zegreatrob.coupling.model.pairassignmentdocument.pairName
import com.zegreatrob.coupling.model.pairassignmentdocument.pairOf
import com.zegreatrob.coupling.stubmodel.stubPlayer
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.testinglibrary.react.RoleOptions
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.render
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.screen
import com.zegreatrob.wrapper.testinglibrary.userevent.UserEvent
import org.w3c.dom.HTMLInputElement
import kotlin.test.Test

class PairSelectorTest {

    @Test
    fun duplicateNamesDistinguishSelections() = asyncSetup(object {
        val alex = stubPlayer().copy(name = "Alex", email = "alex@example.com")
        val otherAlex = stubPlayer().copy(name = "Alex", email = "")
        val sam = stubPlayer().copy(name = "Sam")
        val solo = pairOf(alex)
        val otherSolo = pairOf(otherAlex)
        val paired = pairOf(otherAlex, sam)
        val pairs = listOf(solo, otherSolo, paired)
        val actor = UserEvent.setup()
        var selectedPairs: List<CouplingPair> = listOf(solo)
    }) {
        render {
            PairSelector(pairs = pairs, selectedPairs = selectedPairs, onSelectionChange = { selectedPairs = it })
        }
    } exercise {
        val first = screen.findByRole("checkbox", RoleOptions("Alex (alex@example.com)")) as HTMLInputElement
        val second = screen.findByRole("checkbox", RoleOptions("Alex (${otherAlex.id.value})")) as HTMLInputElement
        val pair = screen.findByRole("checkbox", RoleOptions("Alex (${otherAlex.id.value})-Sam")) as HTMLInputElement
        val checked = listOf(first.checked, second.checked, pair.checked)
        actor.click(second)
        checked
    } verify { checked ->
        checked.assertIsEqualTo(listOf(true, false, false))
        selectedPairs.assertIsEqualTo(listOf(solo, otherSolo))
        screen.getByText("Alex (alex@example.com)").textContent.assertIsEqualTo("Alex (alex@example.com)")
        screen.getByText("Alex (${otherAlex.id.value})-Sam").textContent.assertIsEqualTo("Alex (${otherAlex.id.value})-Sam")
    }

    @Test
    fun onClickWillOutputSelectedPair() = asyncSetup(object {
        val players = (1..4).map { stubPlayer() }
        val pairs = listOf(
            pairOf(players[0], players[1]),
            pairOf(players[0], players[2]),
            pairOf(players[0], players[3]),
        )
        val actor = UserEvent.setup()
        var selectedPairs: List<CouplingPair> = emptyList()
        val firstPair = pairs[0]
    }) {
        render {
            PairSelector(
                pairs = pairs,
                selectedPairs = selectedPairs,
                onSelectionChange = { newSelectedPairs -> selectedPairs = newSelectedPairs },
            )
        }
    } exercise {
        val pairName = firstPair.pairName
        actor.click(screen.findByRole("checkbox", RoleOptions(pairName)))
    } verify {
        selectedPairs.assertIsEqualTo(listOf(firstPair))
    }

    @Test
    fun whenAlreadySelectedClickWillDeselect() = asyncSetup(object {
        val players = (1..4).map { stubPlayer() }
        val pairs = listOf(
            pairOf(players[0], players[1]),
            pairOf(players[0], players[2]),
            pairOf(players[0], players[3]),
        )
        val actor = UserEvent.setup()
        val firstPair = pairs[0]
        var selectedPairs: List<CouplingPair> = listOf(firstPair)
    }) {
        render {
            PairSelector(
                pairs = pairs,
                selectedPairs = selectedPairs,
                onSelectionChange = { newSelectedPairs -> selectedPairs = newSelectedPairs },
            )
        }
    } exercise {
        actor.click(screen.findByRole("checkbox", RoleOptions(firstPair.pairName)))
    } verify {
        selectedPairs.assertIsEqualTo(emptyList())
    }

    @Test
    fun moreThanOnePairCanBeSelected() = asyncSetup(object {
        val players = (1..4).map { stubPlayer() }
        val pairs = listOf(
            pairOf(players[0], players[1]),
            pairOf(players[0], players[2]),
            pairOf(players[0], players[3]),
        )
        val actor = UserEvent.setup()
        val firstPair = pairs[0]
        val thirdPair = pairs[2]
        var selectedPairs: List<CouplingPair> = listOf(thirdPair)
    }) {
        render {
            PairSelector(
                pairs = pairs,
                selectedPairs = selectedPairs,
                onSelectionChange = { newSelectedPairs -> selectedPairs = newSelectedPairs },
            )
        }
    } exercise {
        actor.click(screen.findByRole("checkbox", RoleOptions(firstPair.pairName)))
    } verify {
        selectedPairs.assertIsEqualTo(listOf(firstPair, thirdPair))
    }

    @Test
    fun showsInitialSelections() = asyncSetup(object {
        val players = (1..4).map { stubPlayer() }
        val pairs = listOf(
            pairOf(players[0], players[1]),
            pairOf(players[0], players[2]),
            pairOf(players[0], players[3]),
        )
        val firstPair = pairs[0]
        val thirdPair = pairs[2]
        var selectedPairs: List<CouplingPair> = listOf(thirdPair)
    }) exercise {
        render {
            PairSelector(
                pairs = pairs,
                selectedPairs = selectedPairs,
                onSelectionChange = { newSelectedPairs -> selectedPairs = newSelectedPairs },
            )
        }
    } verify {
        (screen.findByRole("checkbox", RoleOptions(firstPair.pairName)) as HTMLInputElement).checked
            .assertIsEqualTo(false)
        (screen.findByRole("checkbox", RoleOptions(thirdPair.pairName)) as HTMLInputElement).checked
            .assertIsEqualTo(true)
    }
}
