package com.zegreatrob.coupling.client.components.pairassignments

import com.zegreatrob.coupling.client.components.Controls
import com.zegreatrob.coupling.client.components.TestRouter
import com.zegreatrob.coupling.model.CouplingSocketMessage
import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSet
import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSetId
import com.zegreatrob.coupling.model.pairassignmentdocument.pairOf
import com.zegreatrob.coupling.model.pairassignmentdocument.withPins
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.coupling.stubmodel.stubPlayer
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.testinglibrary.react.RoleOptions
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.render
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.screen
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.waitFor
import com.zegreatrob.wrapper.testinglibrary.react.external.RenderOptions
import kotlinx.browser.document
import kotools.types.collection.notEmptyListOf
import org.w3c.dom.HTMLElement
import org.w3c.dom.asList
import react.create
import kotlin.test.Test
import kotlin.time.Clock

class PairAssignmentsTest {

    private val party = PartyDetails(PartyId("Party"))

    @Test
    fun readinessObservesTheSavedPairsAndPrepareLinkTogether() = asyncSetup(object {
        val players = listOf(stubPlayer(), stubPlayer())
        val savedPairs = PairingSet(
            id = PairingSetId.new(),
            date = Clock.System.now(),
            pairs = notEmptyListOf(pairOf(players[0], players[1])).withPins(),
        )
        val ready = mutableListOf<Pair<Int, String?>>()
    }) exercise {
        render(
            TestRouter.create {
                PairAssignments {
                    party = this@PairAssignmentsTest.party
                    boost = null
                    players = this@exercise.players
                    pairs = savedPairs
                    setPairs = {}
                    controls = Controls({ {} }) {}
                    message = CouplingSocketMessage("", emptySet(), null)
                    allowSave = false
                    onReady = {
                        ready += document.querySelectorAll("[data-assigned-pair]").length to
                            screen.getByRole("link", RoleOptions(name = "Prepare to spin!")).getAttribute("href")
                    }
                }
            },
        )
    } verify {
        waitFor {
            ready.toList().assertIsEqualTo(listOf(1 to "/${party.id.value}/prepare/"))
        }
    }

    @Test
    fun willShowInRosterAllPlayersNotInCurrentPairs() = asyncSetup(object {
        val fellow = stubPlayer().copy(name = "fellow")
        val guy = stubPlayer().copy(name = "Guy")

        val rigby = stubPlayer().copy(name = "rigby")
        val nerd = stubPlayer().copy(name = "nerd")
        val pantsmaster = stubPlayer().copy(name = "pantsmaster")

        val players = listOf(rigby, guy, fellow, nerd, pantsmaster)

        var pairAssignments = PairingSet(
            id = PairingSetId.new(),
            date = Clock.System.now(),
            pairs = notEmptyListOf(
                pairOf(
                    stubPlayer().copy(name = "Tom"),
                    stubPlayer().copy(name = "Jerry", avatarType = null),
                ),
                pairOf(fellow, guy),
            ).withPins(),
        )
    }) exercise {
        render(
            PairAssignments.create(
                party = party,
                boost = null,
                players = players,
                pairs = pairAssignments,
                setPairs = { pairAssignments = it },
                controls = Controls({ {} }) {},
                message = CouplingSocketMessage("", emptySet(), null),
                allowSave = false,
            ),
            RenderOptions(wrapper = TestRouter),
        )
    } verify {
        screen.findByText("Unpaired players")
            .parentElement
            ?.querySelectorAll("[data-player-id]")
            ?.asList()
            ?.filterIsInstance<HTMLElement>()
            ?.map { it.getAttribute("data-player-id") }
            .assertIsEqualTo(
                listOf(rigby, nerd, pantsmaster)
                    .map(Player::id)
                    .map { it.value.toString() },
            )
    }

    @Test
    fun whenThereIsNoHistoryWillShowAllPlayersInRoster() = asyncSetup(object {
        val players = listOf(
            stubPlayer().copy(name = "rigby"),
            stubPlayer().copy(name = "Guy"),
            stubPlayer().copy(name = "fellow"),
            stubPlayer().copy(name = "nerd"),
            stubPlayer().copy(name = "pantsmaster"),
        )
    }) exercise {
        render(
            TestRouter.create {
                PairAssignments(
                    party = party,
                    boost = null,
                    players = players,
                    pairs = null,
                    setPairs = {},
                    controls = Controls({ { } }) {},
                    message = CouplingSocketMessage("", emptySet(), null),
                    allowSave = false,
                )
            },
        )
    } verify {
        screen.findByText("Unpaired players")
            .parentElement
            ?.querySelectorAll("[data-player-id]")
            ?.asList()
            ?.filterIsInstance<HTMLElement>()
            ?.map { it.getAttribute("data-player-id") }
            .assertIsEqualTo(players.map(Player::id).map { it.value.toString() })
    }
}
