package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.party.SavePartyCommand
import com.zegreatrob.coupling.action.party.fire
import com.zegreatrob.coupling.action.pin.SavePinCommand
import com.zegreatrob.coupling.action.pin.fire
import com.zegreatrob.coupling.e2e.test.CouplingLogin.sdk
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.pin.Pin
import com.zegreatrob.coupling.model.pin.PinId
import com.zegreatrob.coupling.sdk.CouplingSdkDispatcher
import com.zegreatrob.minassert.assertContains
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.action.ActionCannon
import com.zegreatrob.testmints.async.asyncTestTemplate
import kotlinx.coroutines.await
import kotools.types.text.toNotBlankString
import kotlin.test.Test

private data class PartyBrowserContext(
    val sdk: ActionCannon<CouplingSdkDispatcher>,
    val browser: E2eBrowser,
    val party: PartyDetails,
) {
    suspend fun openPartyConfig() {
        browser.goTo("/${party.id.value}/edit/")
        waitForPartyConfig()
    }

    suspend fun openNewPartyConfig() {
        browser.goTo("/new-party/")
        waitForPartyConfig()
    }

    suspend fun openPinConfig(pinId: String) {
        browser.goTo("/${party.id.value}/pin/$pinId")
        waitForPinConfig()
    }

    suspend fun waitForPartyList() = browser.waitForText("Party List")
    suspend fun waitForPartyConfig() = browser.waitForText("Party Configuration")
    suspend fun waitForPinConfig() = browser.waitForText("Pin Configuration")
    suspend fun waitForPinList() = browser.waitForText("These are your pins.")
}

private data class TwoPartyContext(val browser: E2eBrowser, val first: PartyDetails, val second: PartyDetails)

private suspend fun E2eBrowser.openPartyList() {
    goTo("/parties/")
    waitForText("Party List")
}

private fun withParty(template: PartyDetails) = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}.extend<PartyBrowserContext> { browser, test ->
    val sdk = sdk()
    sdk.withDisposableParty(template) { party -> test(PartyBrowserContext(sdk, browser, party)) }
}

private val withTwoParties = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}.extend<TwoPartyContext> { browser, test ->
    val sdk = sdk()
    sdk.withDisposableParty(PartyDetails(PartyId("party-list-one"), name = "Owned Party One")) { first ->
        sdk.withDisposableParty(PartyDetails(PartyId("party-list-two"), name = "Owned Party Two")) { second ->
            test(TwoPartyContext(browser, first, second))
        }
    }
}

private val partyForNavigation = withParty(PartyDetails(PartyId("party-list-nav"), name = "Party Navigation"))
private val partyForNewLink = withParty(PartyDetails(PartyId("party-list-new"), name = "Party New Link"))
private val partyForEditing = withParty(PartyDetails(PartyId("party-config-edit"), name = "Original Party"))
private val partyWithBasicInformation = withParty(
    PartyDetails(PartyId("party-config-info"), name = "Basic Party", email = "party@example.test"),
)
private val partyForDeletion = withParty(PartyDetails(PartyId("party-config-delete"), name = "Party To Delete"))
private val partyForNewId = withParty(PartyDetails(PartyId("party-config-new-id"), name = "Party New Id"))
private val partyForDefaultRule = withParty(PartyDetails(PartyId("party-config-default-rule"), name = "Party Default Rule"))
private val partyForNewPin = withParty(PartyDetails(PartyId("pin-config-create"), name = "Pin Create Party"))
private val partyForNewPinEdit = withParty(PartyDetails(PartyId("pin-config-edit-new"), name = "Pin Edit Party"))
private val partyForPinAttributes = withParty(PartyDetails(PartyId("pin-config-attributes"), name = "Pin Attributes Party"))
private val partyForPinDeletion = withParty(PartyDetails(PartyId("pin-config-delete"), name = "Pin Delete Party"))

class PartyAndPinConfigE2ETest {

    @Test
    fun partyListShowsOwnedParties() = withTwoParties {
        browser.openPartyList()
    } exercise {
        browser.readPartyCards()
    } verify { cards ->
        cards.assertContains(PartyCardView(first.id.value.toString(), first.name))
        cards.assertContains(PartyCardView(second.id.value.toString(), second.name))
        browser.element("[data-party-id=\"${first.id.value}\"]").waitForVisible()
        browser.element("[data-party-id=\"${second.id.value}\"]").waitForVisible()
    }

    @Test
    fun partyCardNavigatesToItsPartyPage() = partyForNavigation {
        browser.openPartyList()
    } exercise {
        browser.element("[data-party-id=\"${party.id.value}\"]").click()
        waitUntil(5_000L) { browser.path() == "/${party.id.value}/pairAssignments/current/" }
    } verify {
        browser.path().assertIsEqualTo("/${party.id.value}/pairAssignments/current/")
    }

    @Test
    fun newPartyLinkOpensPartyConfiguration() = partyForNewLink {
        browser.openPartyList()
    } exercise {
        browser.link("Form a new party!").click()
        waitForPartyConfig()
    } verify { browser.path().assertIsEqualTo("/new-party/") }

    @Test
    fun partyEditsAreSavedAndReloaded() = partyForEditing {
        openPartyConfig()
    } exercise {
        browser.textbox("Name").fill("Different name")
        browser.checkbox("Enable Call Signs").click()
        browser.checkbox("Enable Badges").click()
        browser.textbox("Default Badge Name").fill("New Default Badge Name")
        browser.textbox("Alt Badge Name").fill("New Alt Badge Name")
        browser.select("Pairing Rule").selectOption("Prefer Different Badges (Beta)")
        browser.button("Save").click()
        browser.waitForText("Different name")
        openPartyConfig()
    } verify {
        browser.textbox("Name").value().assertIsEqualTo("Different name")
        browser.checkbox("Enable Call Signs").checked().assertIsEqualTo(true)
        browser.checkbox("Enable Badges").checked().assertIsEqualTo(true)
        browser.textbox("Default Badge Name").value().assertIsEqualTo("New Default Badge Name")
        browser.textbox("Alt Badge Name").value().assertIsEqualTo("New Alt Badge Name")
        browser.select("Pairing Rule").selectedLabel().assertIsEqualTo("Prefer Different Badges (Beta)")
    }

    @Test
    fun partyBasicInformationIsShown() = partyWithBasicInformation() exercise {
        openPartyConfig()
    } verify {
        listOf(browser.textbox("Name").value(), browser.textbox("Email").value())
            .assertIsEqualTo(listOf(party.name, party.email))
    }

    @Test
    fun deletingPartyRemovesItsCard() = partyForDeletion {
        openPartyConfig()
    } exercise {
        browser.button("Retire").click()
        waitForPartyList()
        browser.readPartyCards()
    } verifyAnd { cards ->
        cards.none { it.id == party.id.value.toString() }.assertIsEqualTo(true)
    } teardown {
        // Restore the deleted fixture so the disposable-party cleanup can remove it.
        sdk.fire(SavePartyCommand(party))
    }

    @Test
    fun newPartyIdFieldAcceptsText() = partyForNewId {
        openNewPartyConfig()
    } exercise {
        browser.textbox("Unique Id").fill("oopsie")
    } verify {
        browser.textbox("Unique Id").value().assertIsEqualTo("oopsie")
    }

    @Test
    fun newPartyDefaultsToLongestTimePairing() = partyForDefaultRule {
        openNewPartyConfig()
    } exercise {
        browser.select("Pairing Rule").selectedLabel()
    } verify { it.assertIsEqualTo("Prefer Longest Time") }

    @Test
    fun newPinIsSaved() = partyForNewPin {
        openPinConfig("new")
    } exercise {
        browser.textbox("Name").fill("Excellent pin name")
        browser.button("Save").click()
    } verify { browser.waitForText("Excellent pin name") }

    @Test
    fun newlyCreatedPinCanBeOpenedForEditing() = partyForNewPinEdit {
        openPinConfig("new")
    } exercise {
        browser.textbox("Name").fill("Awesome pin name")
        browser.button("Save").click()
        browser.waitForText("Awesome pin name")
        val pinId = browser.readPinCards().first { it.name == "Awesome pin name" }.id
        val navigation = browser.navigateBy { browser.link("Awesome pin name").click() }
        waitForPinConfig()
        pinId to navigation
    } verify { (pinId, navigation) ->
        navigation.assertIsEqualTo(Navigation("/${party.id.value}/pin/$pinId", emptyList()))
    }

    @Test
    fun existingPinAttributesAreShown() = partyForPinAttributes {
        val pin = Pin(PinId("pin-config-attributes-pin".toNotBlankString().getOrThrow()), icon = "icon-star", name = "Named Pin")
        sdk.fire(SavePinCommand(party.id, pin))
    } exercise {
        openPinConfig("pin-config-attributes-pin")
    } verify {
        listOf(browser.textbox("Name").value(), browser.textbox("Icon").value())
            .assertIsEqualTo(listOf("Named Pin", "icon-star"))
    }

    @Test
    fun deletingPinRemovesItFromPinList() = partyForPinDeletion {
        val pin = Pin(PinId("pin-config-delete-pin".toNotBlankString().getOrThrow()), icon = "icon-trash", name = "Pin To Delete")
        sdk.fire(SavePinCommand(party.id, pin))
        openPinConfig(pin.id.value.toString())
    } exercise {
        browser.navigateBy { browser.button("Retire").click() }
    } verify { navigation ->
        navigation.assertIsEqualTo(Navigation("/${party.id.value}/pins", listOf("Are you sure you want to delete this pin?")))
        waitForPinList()
        browser.readPinCards().none { it.name == "Pin To Delete" }.assertIsEqualTo(true)
    }
}
