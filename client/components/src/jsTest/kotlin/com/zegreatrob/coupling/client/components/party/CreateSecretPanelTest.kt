package com.zegreatrob.coupling.client.components.party

import com.zegreatrob.coupling.action.secret.CreateSecretCommand
import com.zegreatrob.coupling.client.components.StubDispatcher
import com.zegreatrob.coupling.stubmodel.stubPartyId
import com.zegreatrob.coupling.stubmodel.stubSecret
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.testinglibrary.react.RoleOptions
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact
import com.zegreatrob.wrapper.testinglibrary.userevent.UserEvent
import js.globals.globalThis
import org.w3c.dom.HTMLInputElement
import kotlin.test.Test

class CreateSecretPanelTest {
    @Test
    fun givenNoDescriptionClickWillNotFireCreateCommand() = asyncSetup(object {
        val partyId = stubPartyId()
        val dispatcher = StubDispatcher()
        val actor = UserEvent.setup()
    }) {
        globalThis["alert"] = {}
        TestingLibraryReact.render { CreateSecretPanel(partyId, dispatcher.func()) }
    } exercise {
        actor.click(TestingLibraryReact.screen.findByRole("button", RoleOptions("Create New Secret")))
    } verify {
        dispatcher.receivedActions
            .assertIsEqualTo(emptyList())
    }

    @Test
    fun givenDescriptionClickWillFireCreateCommand() = asyncSetup(object {
        val partyId = stubPartyId()
        val dispatcher = StubDispatcher()
        val description = "We represent the lolly-pop kids!"
        val actor = UserEvent.setup()
    }) {
        TestingLibraryReact.render { CreateSecretPanel(partyId, dispatcher.func()) }
    } exercise {
        actor.type(TestingLibraryReact.screen.findByLabelText("Description"), description)
        actor.click(TestingLibraryReact.screen.findByRole("button", RoleOptions("Create New Secret")))
    } verify {
        dispatcher.receivedActions
            .assertIsEqualTo(listOf(CreateSecretCommand(partyId, description)))
    }

    @Test
    fun readOnlySelectionLimitsTheIssuedSecret() = asyncSetup(object {
        val partyId = stubPartyId()
        val dispatcher = StubDispatcher()
        val actor = UserEvent.setup()
    }) {
        TestingLibraryReact.render { CreateSecretPanel(partyId, dispatcher.func()) }
        actor.type(TestingLibraryReact.screen.getByLabelText("Description"), "Reports")
        actor.click(TestingLibraryReact.screen.getByRole("radio", RoleOptions("Read-only")))
    } exercise {
        actor.click(TestingLibraryReact.screen.getByRole("button", RoleOptions("Create New Secret")))
    } verify {
        dispatcher.receivedActions.assertIsEqualTo(listOf(CreateSecretCommand(partyId, "Reports", readOnly = true)))
    }

    @Test
    fun listedSecretsShowTheirSavedAccess() = asyncSetup(object {
        val partyId = stubPartyId()
        val dispatcher = StubDispatcher()
        val full = stubSecret().copy(description = "Automation")
        val restricted = stubSecret().copy(description = "Reports", readOnly = true)
    }) exercise {
        TestingLibraryReact.render { SecretView(partyId, listOf(full, restricted), dispatcher.func(), {}) }
    } verify {
        val screen = TestingLibraryReact.screen
        screen.getByText("Automation").parentElement?.textContent?.contains("Full access").assertIsEqualTo(true)
        screen.getByText("Reports").parentElement?.textContent?.contains("Read-only").assertIsEqualTo(true)
    }

    @Test
    fun givenSuccessfulCommandWillShowSecretIdAndSecretValue() = asyncSetup(object {
        val partyId = stubPartyId()
        val dispatcher = StubDispatcher.Channel()
        val description = "We represent the lolly-pop kids!"
        val actor = UserEvent.setup()
        val expectedSecret = stubSecret().copy(readOnly = true)
        val expectedSecretValue = "Don't tell nobody!"
    }) {
        TestingLibraryReact.render { CreateSecretPanel(partyId, dispatcher.func()) }
        actor.type(TestingLibraryReact.screen.findByLabelText("Description"), description)
        actor.click(TestingLibraryReact.screen.getByRole("radio", RoleOptions("Read-only")))
    } exercise {
        actor.click(TestingLibraryReact.screen.findByRole("button", RoleOptions("Create New Secret")))
        TestingLibraryReact.act {
            dispatcher.onActionReturn(Pair(expectedSecret, expectedSecretValue))
        }
    } verify {
        TestingLibraryReact.screen.getByText("Created with read-only access.").textContent.assertIsEqualTo("Created with read-only access.")
        val idInput = TestingLibraryReact.screen.getByLabelText("Secret ID") as HTMLInputElement
        val valueInput = TestingLibraryReact.screen.getByLabelText("Secret Value") as HTMLInputElement
        valueInput.value.assertIsEqualTo(expectedSecretValue)
        idInput.value.assertIsEqualTo(expectedSecret.id.value.toString())
    }
}
