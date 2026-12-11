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
    val browser: E2eBrowser,
) {
    val currentPairsPath get() = "/${party.id.value}/pairAssignments/current/"

    suspend fun savePlayers(vararg players: Player) {
        players.forEach { sdk.fire(SavePlayerCommand(party.id, it)) }
    }

    suspend fun openPlayerConfig(player: Player) = openPlayerConfig(player.id.value.toString())

    suspend fun openNewPlayerConfig() = openPlayerConfig("new")

    private suspend fun openPlayerConfig(playerPath: String) {
        browser.goTo("/${party.id.value}/player/$playerPath")
        browser.waitForText("Player Configuration")
    }

    /** A save finishes when the reloaded roster shows the name. If it never does, the assertion reports what is shown. */
    suspend fun awaitRosterIncludes(name: String) = waitUntil(6_000) { name in browser.readPlayerConfig().rosterNames }
}

private fun configPlayer(id: String, name: String) = defaultPlayer.copy(
    id = PlayerId(id.toNotBlankString().getOrThrow()),
    name = name,
)

private val morgan = configPlayer("morgan", "Morgan")

private fun partyConfiguredAs(template: PartyDetails) = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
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
        openNewPlayerConfig()
    } exercise {
        listOf("Avery", "Blake", "Casey").forEach { name ->
            browser.textbox("Name").fill(name)
            browser.button("Save").click()
            awaitRosterIncludes(name)
        }
    } verify {
        sdk.fire(GqlQuery(PartyPlayersDetailsQuery(party.id)))
            ?.party?.playerList?.map { it.playerDetails.name }
            .assertIsEqualTo(listOf("Avery", "Blake", "Casey"))
    }

    class WithMorganOnTheirConfigPage {
        private val morganOnTheirConfigPage = plainParty.extend<PlayerConfigContext>(
            sharedSetup = { context ->
                context.apply {
                    savePlayers(morgan)
                    openPlayerConfig(morgan)
                }
            },
        )

        @Test
        fun whenNothingHasChangedWillNotAlertOnLeaving() = morganOnTheirConfigPage() exercise {
            browser.navigateBy { browser.element("[data-party-id]").click() }
        } verify { navigation ->
            navigation.assertIsEqualTo(Navigation(currentPairsPath, dialogs = emptyList()))
        }

        @Test
        fun whenNameIsChangedWillGetAlertOnLeaving() = morganOnTheirConfigPage {
            browser.textbox("Name").fill(RENAMED)
        } exercise {
            browser.navigateBy { browser.element("[data-party-id]").click() }
        } verify { navigation ->
            navigation.assertIsEqualTo(Navigation(currentPairsPath, dialogs = listOf(UNSAVED_DATA_PROMPT)))
        }

        @Test
        fun whenNameIsChangedThenSaveWillNotGetAlertOnLeaving() = morganOnTheirConfigPage {
            browser.textbox("Name").fill(RENAMED)
            browser.button("Save").click()
            awaitRosterIncludes(RENAMED)
        } exercise {
            browser.navigateBy { browser.element("[data-party-id]").click() }
        } verify { navigation ->
            navigation.assertIsEqualTo(Navigation(currentPairsPath, dialogs = emptyList()))
            openPlayerConfig(morgan)
            browser.textbox("Name").value().assertIsEqualTo(RENAMED)
        }

        @Test
        fun savingWithNoNameWillShowDefaultName() = morganOnTheirConfigPage {
            browser.textbox("Name").fill("")
            browser.button("Save").click()
            awaitRosterIncludes("Unknown")
        } exercise {
            browser.navigateBy { browser.element("[data-party-id]").click() }
        } verify { navigation ->
            navigation.assertIsEqualTo(Navigation(currentPairsPath, dialogs = emptyList()))
            openPlayerConfig(morgan)
            browser.readPlayerConfig().cardName.assertIsEqualTo("Unknown")
        }

        @Test
        fun whenRetireIsClickedWillAlertAndOnAcceptRedirect() = morganOnTheirConfigPage() exercise {
            browser.navigateBy { browser.button("Retire").click() }
        } verify { navigation ->
            navigation.assertIsEqualTo(
                Navigation(currentPairsPath, dialogs = listOf("Are you sure you want to delete this player?")),
            )
        }
    }

    class WithPartyWithManyPlayers {
        private val rosterOfFive = listOf("Ash", "Blair", "Cam", "Drew", "Eden")
            .map { name -> configPlayer(name.lowercase(), name) }

        @Test
        fun willShowAllPlayers() = plainParty {
            savePlayers(*rosterOfFive.toTypedArray())
        } exercise {
            openPlayerConfig(rosterOfFive.first())
            browser.readPlayerConfig()
        } verify { view ->
            view.rosterNames.assertIsEqualTo(rosterOfFive.map(Player::name))
        }
    }

    class WhenPartyHasBadgingDisabled {
        @Test
        fun willNotShowBadgeSelector() = plainParty {
            savePlayers(morgan)
        } exercise {
            openPlayerConfig(morgan)
            browser.readPlayerConfig()
        } verify { view ->
            view.badgeOptions.assertIsEqualTo(emptyList())
        }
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
            savePlayers(morgan)
            openPlayerConfig(morgan)
        } exercise {
            browser.select("Badge").selectOption("Badge 2")
            browser.button("Save").click()
            awaitRosterIncludes(morgan.name)
            openPlayerConfig(morgan)
            browser.readPlayerConfig()
        } verify { view ->
            view.selectedBadge.assertIsEqualTo("Badge 2")
        }
    }

    class WhenPartyHasCallSignsEnabled {
        @Test
        fun adjectiveAndNounCanBeSaved() = callSignParty {
            savePlayers(morgan)
            openPlayerConfig(morgan)
        } exercise {
            browser.combobox("Call-Sign Adjective").fill("Superior")
            browser.combobox("Call-Sign Noun").fill("Spider-Man")
            browser.button("Save").click()
            awaitRosterIncludes(morgan.name)
        } verify {
            openPlayerConfig(morgan)
            listOf(browser.combobox("Call-Sign Adjective").value(), browser.combobox("Call-Sign Noun").value())
                .assertIsEqualTo(listOf("Superior", "Spider-Man"))
        }
    }

    class WhenPlayerIsDeleted {
        @Test
        fun playerAttributesCanBeSeen() = plainParty {
            savePlayers(morgan)
            sdk.fire(DeletePlayerCommand(party.id, morgan.id))
        } exercise {
            openPlayerConfig(morgan)
        } verify {
            browser.textbox("Name").value().assertIsEqualTo(morgan.name)
        }
    }

    class WithOnePartyNoPlayers {
        @Test
        fun willSuggestCallSign() = callSignParty() exercise {
            openNewPlayerConfig()
        } verify {
            browser.combobox("Call-Sign Adjective").value().isBlank().assertIsEqualTo(false)
            browser.combobox("Call-Sign Noun").value().isBlank().assertIsEqualTo(false)
        }
    }
}
