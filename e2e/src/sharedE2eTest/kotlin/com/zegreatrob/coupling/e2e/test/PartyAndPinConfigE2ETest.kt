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
    val secondParty: PartyDetails = party,
) {
    suspend fun openPartyList() {
        browser.goTo("/parties/")
        waitForPartyList()
    }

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

private fun withParty(template: PartyDetails) = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}.extend<PartyBrowserContext> { browser, test ->
    val sdk = sdk()
    sdk.withDisposableParty(template) { party -> test(PartyBrowserContext(sdk, browser, party)) }
}

private fun withTwoParties() = asyncTestTemplate<E2eBrowser> { test ->
    withE2eBrowser { browser -> test(browser) }.await()
}.extend<PartyBrowserContext> { browser, test ->
    val sdk = sdk()
    sdk.withDisposableParty(PartyDetails(PartyId("party-list-one"), name = "Owned Party One")) { first ->
        sdk.withDisposableParty(PartyDetails(PartyId("party-list-two"), name = "Owned Party Two")) { second ->
            test(PartyBrowserContext(sdk, browser, first, second))
        }
    }
}

private val partyIds: () -> Array<String> = js("(function() { return Array.from(document.querySelectorAll('[data-party-id]')).map(card => card.getAttribute('data-party-id')); })")
private val partyNames: () -> Array<String> = js("(function() { return Array.from(document.querySelectorAll('[data-party-id]')).map(card => card.innerText); })")
private val partyFormSnapshot: () -> PartyFormSnapshot = js("(function() { const value = name => { const field = Array.from(document.querySelectorAll('input')).find(input => input.labels && Array.from(input.labels).some(label => label.innerText.trim() === name)); return field ? field.value : null; }; const checkbox = name => Array.from(document.querySelectorAll('input[type=checkbox]')).find(input => input.labels && Array.from(input.labels).some(label => label.innerText.trim() === name)); const checked = document.querySelector('#pairing-rule option:checked'); const callSigns = checkbox('Enable Call Signs'); const badges = checkbox('Enable Badges'); return { name: value('Name'), email: value('Email'), id: value('Unique Id'), callSigns: callSigns ? callSigns.checked : false, badges: badges ? badges.checked : false, defaultBadge: value('Default Badge Name'), altBadge: value('Alt Badge Name'), pairingRule: checked ? checked.label : null }; })")
private val pinFormSnapshot: () -> PinFormSnapshot = js("(function() { const value = name => { const field = Array.from(document.querySelectorAll('input')).find(input => input.labels && Array.from(input.labels).some(label => label.innerText.trim() === name)); return field ? field.value : null; }; const cards = Array.from(document.querySelectorAll('.pin-name')); return { name: value('Name'), icon: value('Icon'), pinIds: cards.map(card => card.closest('a').querySelector('[data-pin-button]').getAttribute('data-pin-button')), pinNames: cards.map(card => card.innerText) }; })")
private external interface PartyFormSnapshot {
    val name: String?
    val email: String?
    val id: String?
    val callSigns: Boolean
    val badges: Boolean
    val defaultBadge: String?
    val altBadge: String?
    val pairingRule: String?
}
private external interface PinFormSnapshot {
    val name: String?
    val icon: String?
    val pinIds: Array<String>
    val pinNames: Array<String>
}

class PartyAndPinConfigE2ETest {

    @Test
    fun partyListShowsOwnedParties() = withTwoParties()() {
        openPartyList()
    } exercise {
        browser.evaluate(partyIds)
    } verify { cards ->
        cards.toList().assertContains(party.id.value.toString())
        cards.toList().assertContains(secondParty.id.value.toString())
        browser.evaluate(partyNames).toList().assertContains(party.name)
        browser.evaluate(partyNames).toList().assertContains(secondParty.name)
    }

    @Test
    fun partyCardNavigatesToItsPartyPage() = withParty(PartyDetails(PartyId("party-list-nav"), name = "Party Navigation"))() {
        openPartyList()
    } exercise {
        browser.element("[data-party-id=\"${party.id.value}\"]").click()
        waitUntil(5_000L) { browser.path() == "/${party.id.value}/pairAssignments/current/" }
    } verify {
        browser.path().assertIsEqualTo("/${party.id.value}/pairAssignments/current/")
    }

    @Test
    fun newPartyLinkOpensPartyConfiguration() = withParty(PartyDetails(PartyId("party-list-new"), name = "Party New Link"))() {
        openPartyList()
    } exercise {
        browser.link("Form a new party!").click()
        waitForPartyConfig()
    } verify { browser.path().assertIsEqualTo("/new-party/") }

    @Test
    fun partyEditsAreSavedAndReloaded() = withParty(PartyDetails(PartyId("party-config-edit"), name = "Original Party"))() {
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
        browser.evaluate(partyFormSnapshot).let { view ->
            view.name.assertIsEqualTo("Different name")
            view.callSigns.assertIsEqualTo(true)
            view.badges.assertIsEqualTo(true)
            view.defaultBadge.assertIsEqualTo("New Default Badge Name")
            view.altBadge.assertIsEqualTo("New Alt Badge Name")
            view.pairingRule.assertIsEqualTo("Prefer Different Badges (Beta)")
        }
    }

    @Test
    fun partyBasicInformationIsShown() = withParty(PartyDetails(PartyId("party-config-info"), name = "Basic Party", email = "party@example.test"))() exercise {
        openPartyConfig()
    } verify {
        browser.evaluate(partyFormSnapshot).let {
            it.name.assertIsEqualTo(party.name)
            it.email.assertIsEqualTo(party.email)
        }
    }

    @Test
    fun deletingPartyRemovesItsCard() = withParty(PartyDetails(PartyId("party-config-delete"), name = "Party To Delete"))() {
        openPartyConfig()
    } exercise {
        browser.button("Retire").click()
        waitForPartyList()
        val partyIdsBeforeRestore = browser.evaluate(partyIds).toList()
        sdk.fire(SavePartyCommand(party))
        partyIdsBeforeRestore
    } verify {
        it.none { id -> id == party.id.value.toString() }.assertIsEqualTo(true)
    }

    @Test
    fun newPartyIdFieldAcceptsText() = withParty(PartyDetails(PartyId("party-config-new-id"), name = "Party New Id"))() {
        openNewPartyConfig()
    } exercise {
        browser.textbox("Unique Id").fill("oopsie")
    } verify {
        browser.evaluate(partyFormSnapshot).id.assertIsEqualTo("oopsie")
    }

    @Test
    fun newPartyDefaultsToLongestTimePairing() = withParty(PartyDetails(PartyId("party-config-default-rule"), name = "Party Default Rule"))() {
        openNewPartyConfig()
    } exercise {
        browser.evaluate(partyFormSnapshot).pairingRule
    } verify { it.assertIsEqualTo("Prefer Longest Time") }

    @Test
    fun newPinIsSaved() = withParty(PartyDetails(PartyId("pin-config-create"), name = "Pin Create Party"))() {
        openPinConfig("new")
    } exercise {
        browser.textbox("Name").fill("Excellent pin name")
        browser.button("Save").click()
        waitUntil(6_000) { "Excellent pin name" in browser.evaluate(pinFormSnapshot).pinNames.toList() }
    } verify { browser.evaluate(pinFormSnapshot).pinNames.toList().assertContains("Excellent pin name") }

    @Test
    fun newlyCreatedPinCanBeOpenedForEditing() = withParty(PartyDetails(PartyId("pin-config-edit-new"), name = "Pin Edit Party"))() {
        openPinConfig("new")
    } exercise {
        browser.textbox("Name").fill("Awesome pin name")
        browser.button("Save").click()
        waitUntil(6_000) { "Awesome pin name" in browser.evaluate(pinFormSnapshot).pinNames.toList() }
        val view = browser.evaluate(pinFormSnapshot)
        val pinIndex = view.pinNames.indexOf("Awesome pin name")
        val pinId = view.pinIds[pinIndex]
        val navigation = browser.navigateBy { browser.element("[data-pin-button=\"$pinId\"]").click() }
        waitForPinConfig()
        pinId to navigation
    } verify { (pinId, navigation) ->
        navigation.assertIsEqualTo(Navigation("/${party.id.value}/pin/$pinId", emptyList()))
    }

    @Test
    fun existingPinAttributesAreShown() = withParty(PartyDetails(PartyId("pin-config-attributes"), name = "Pin Attributes Party"))() {
        val pin = Pin(PinId("pin-config-attributes-pin".toNotBlankString().getOrThrow()), icon = "icon-star", name = "Named Pin")
        sdk.fire(SavePinCommand(party.id, pin))
    } exercise {
        openPinConfig("pin-config-attributes-pin")
    } verify {
        browser.evaluate(pinFormSnapshot).let { listOf(it.name, it.icon).assertIsEqualTo(listOf("Named Pin", "icon-star")) }
    }

    @Test
    fun deletingPinRemovesItFromPinList() = withParty(PartyDetails(PartyId("pin-config-delete"), name = "Pin Delete Party"))() {
        val pin = Pin(PinId("pin-config-delete-pin".toNotBlankString().getOrThrow()), icon = "icon-trash", name = "Pin To Delete")
        sdk.fire(SavePinCommand(party.id, pin))
        openPinConfig(pin.id.value.toString())
    } exercise {
        browser.navigateBy { browser.button("Retire").click() }
    } verify { navigation ->
        navigation.assertIsEqualTo(Navigation("/${party.id.value}/pins", listOf("Are you sure you want to delete this pin?")))
        waitForPinList()
        browser.evaluate(pinFormSnapshot).pinNames.toList().contains("Pin To Delete").assertIsEqualTo(false)
    }
}
