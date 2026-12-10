package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.player.DeletePlayerCommand
import com.zegreatrob.coupling.action.player.SavePlayerCommand
import com.zegreatrob.coupling.action.player.fire
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer
import com.zegreatrob.coupling.sdk.CouplingSdkDispatcher
import com.zegreatrob.coupling.sdk.gql.GqlQuery
import com.zegreatrob.coupling.sdk.schema.PartyPlayersDetailsQuery
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.action.ActionCannon
import com.zegreatrob.testmints.async.asyncTestTemplate
import kotlinx.coroutines.await
import kotools.types.text.toNotBlankString
import kotlin.test.Test

internal class PlayerConfigContext(
    val sdk: ActionCannon<CouplingSdkDispatcher>,
    val party: PartyDetails,
    val browser: PlayerConfigBrowser,
) {
    val player = configPlayer("morgan", "Morgan")
    val currentPairsPath get() = "/${party.id.value}/pairAssignments/current/"

    suspend fun savePlayers(vararg players: Player = arrayOf(player)) {
        players.forEach { sdk.fire(SavePlayerCommand(party.id, it)) }
    }
}

private fun configPlayer(id: String, name: String) = defaultPlayer.copy(
    id = PlayerId(id.toNotBlankString().getOrThrow()),
    name = name,
)

private fun partyConfiguredAs(template: PartyDetails) = asyncTestTemplate<PlayerConfigBrowser> { test ->
    drivePlayerConfig { browser -> test(browser) }.await()
}.extend<PlayerConfigContext> { browser, test ->
    val sdk = sdk()
    sdk.withDisposableParty(template) { party -> test(PlayerConfigContext(sdk, party, browser)) }
}

private val plainParty = partyConfiguredAs(PartyDetails(PartyId("player-config"), name = "Config Crew"))

private val callSignParty = partyConfiguredAs(
    PartyDetails(PartyId("call-sign-config"), name = "Call Sign Crew", callSignsEnabled = true),
)

private const val UNSAVED_DATA_PROMPT = "You have unsaved data. Press OK to leave without saving."
private const val RENAMED = "Completely Different Name"

class PlayerConfigPageE2ETest {

    @Test
    fun newPlayerWillAlwaysBeUnique() = plainParty {
        browser.goToNew(party.id)
    } exercise {
        listOf("Avery", "Blake", "Casey").forEach { name ->
            browser.enterName(name)
            browser.save(expectedRosterName = name)
        }
    } verify {
        sdk.fire(GqlQuery(PartyPlayersDetailsQuery(party.id)))
            ?.party?.playerList?.map { it.playerDetails.name }
            .assertIsEqualTo(listOf("Avery", "Blake", "Casey"))
    }

    class WithOnePartyOnePlayer {
        private val partyWithPlayerOnTheirConfigPage = plainParty.extend<PlayerConfigContext>(
            sharedSetup = { context ->
                context.apply {
                    savePlayers()
                    browser.goTo(party.id, player.id)
                }
            },
        )

        @Test
        fun whenNothingHasChangedWillNotAlertOnLeaving() = partyWithPlayerOnTheirConfigPage() exercise {
            browser.leaveThroughPartyCard()
        } verify { departure ->
            departure.assertIsEqualTo(Departure(currentPairsPath, dialogs = emptyList()))
        }

        @Test
        fun whenNameIsChangedWillGetAlertOnLeaving() = partyWithPlayerOnTheirConfigPage {
            browser.enterName(RENAMED)
        } exercise {
            browser.leaveThroughPartyCard()
        } verify { departure ->
            departure.assertIsEqualTo(Departure(currentPairsPath, dialogs = listOf(UNSAVED_DATA_PROMPT)))
        }

        @Test
        fun whenNameIsChangedThenSaveWillNotGetAlertOnLeaving() = partyWithPlayerOnTheirConfigPage {
            browser.enterName(RENAMED)
            browser.save(expectedRosterName = RENAMED)
        } exercise {
            browser.leaveThroughPartyCard()
        } verify { departure ->
            (departure to browser.goTo(party.id, player.id).name)
                .assertIsEqualTo(Departure(currentPairsPath, dialogs = emptyList()) to RENAMED)
        }

        @Test
        fun savingWithNoNameWillShowDefaultName() = partyWithPlayerOnTheirConfigPage {
            browser.enterName("")
            browser.save(expectedRosterName = "Unknown")
        } exercise {
            browser.leaveThroughPartyCard()
        } verify { departure ->
            (departure to browser.goTo(party.id, player.id).cardName)
                .assertIsEqualTo(Departure(currentPairsPath, dialogs = emptyList()) to "Unknown")
        }

        @Test
        fun whenRetireIsClickedWillAlertAndOnAcceptRedirect() = partyWithPlayerOnTheirConfigPage() exercise {
            browser.retire()
        } verify { departure ->
            departure.assertIsEqualTo(
                Departure(currentPairsPath, dialogs = listOf("Are you sure you want to delete this player?")),
            )
        }

        @Test
        fun whenPartyDoesNotHaveBadgingEnabledWillNotShowBadgeSelector() = plainParty {
            savePlayers()
        } exercise {
            browser.goTo(party.id, player.id)
        } verify { view ->
            view.badgeOptions.assertIsEqualTo(emptyList())
        }
    }

    class WithPartyWithManyPlayers {
        @Test
        fun willShowAllPlayers() = plainParty {
            savePlayers(*rosterOfFive)
        } exercise {
            browser.goTo(party.id, rosterOfFive.first().id)
        } verify { view ->
            view.rosterNames.assertIsEqualTo(rosterOfFive.map(Player::name))
        }

        private val rosterOfFive = listOf("Ash", "Blair", "Cam", "Drew", "Eden")
            .map { name -> configPlayer(name.lowercase(), name) }
            .toTypedArray()
    }

    class WhenPartyHasBadgingEnabled {
        private val badgeParty = partyConfiguredAs(
            PartyDetails(
                PartyId("badge-config"),
                name = "Badge Crew",
                badgesEnabled = true,
                defaultBadgeName = "Badge 1",
                alternateBadgeName = "Badge 2",
            ),
        )

        @Test
        fun willRememberBadgeSelection() = badgeParty {
            savePlayers(player.copy(avatarType = null))
            browser.goTo(party.id, player.id)
        } exercise {
            browser.selectBadge("Badge 2")
            browser.save(expectedRosterName = player.name)
            browser.goTo(party.id, player.id)
        } verify { view ->
            view.selectedBadge.assertIsEqualTo("Badge 2")
        }
    }

    class WhenPartyHasCallSignsEnabled {
        @Test
        fun adjectiveAndNounCanBeSaved() = callSignParty {
            savePlayers()
            browser.goTo(party.id, player.id)
        } exercise {
            browser.enterCallSign(adjective = "Superior", noun = "Spider-Man")
            browser.save(expectedRosterName = player.name)
        } verify {
            browser.goTo(party.id, player.id).callSign
                .assertIsEqualTo("Superior" to "Spider-Man")
        }
    }

    class WhenPlayerIsDeleted {
        @Test
        fun playerAttributesCanBeSeen() = plainParty {
            savePlayers()
            sdk.fire(DeletePlayerCommand(party.id, player.id))
        } exercise {
            browser.goTo(party.id, player.id)
        } verify { view ->
            view.name.assertIsEqualTo(player.name)
        }
    }

    class WithOnePartyNoPlayers {
        @Test
        fun willSuggestCallSign() = callSignParty() exercise {
            browser.goToNew(party.id)
        } verify { view ->
            view.callSign?.toList()?.map(String::isNotBlank)
                .assertIsEqualTo(listOf(true, true))
        }
    }
}
