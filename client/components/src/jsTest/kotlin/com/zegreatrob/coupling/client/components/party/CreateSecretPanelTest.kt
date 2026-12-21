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
import kotlin.time.Instant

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
        TestingLibraryReact.render { CreateSecretPanel(partyId, dispatcher.func(), true) }
    } exercise {
        actor.type(TestingLibraryReact.screen.findByLabelText("Description"), description)
        actor.click(TestingLibraryReact.screen.findByRole("button", RoleOptions("Create New Secret")))
    } verify {
        dispatcher.receivedActions
            .assertIsEqualTo(listOf(CreateSecretCommand(partyId, description)))
    }

    @Test
    fun temporaryReadOnlyAccessEndsAtTheChosenUtcMinute() = asyncSetup(object {
        val partyId = stubPartyId()
        val dispatcher = StubDispatcher()
        val actor = UserEvent.setup()
    }) {
        TestingLibraryReact.render { CreateSecretPanel(partyId, dispatcher.func(), true) }
        actor.type(TestingLibraryReact.screen.getByLabelText("Description"), "Reports")
        actor.click(TestingLibraryReact.screen.getByRole("radio", RoleOptions("Read-only")))
        val input = TestingLibraryReact.screen.getByLabelText("Expiration (UTC)") as HTMLInputElement
        input.value = "2099-06-15T13:45"
    } exercise {
        actor.click(TestingLibraryReact.screen.getByRole("button", RoleOptions("Create New Secret")))
    } verify {
        dispatcher.receivedActions.assertIsEqualTo(
            listOf(CreateSecretCommand(partyId, "Reports", readOnly = true, expiresAt = Instant.parse("2099-06-15T13:45:00Z"))),
        )
    }

    @Test
    fun pastDeadlineBlocksCreation() = asyncSetup(object {
        val partyId = stubPartyId()
        val dispatcher = StubDispatcher()
        val actor = UserEvent.setup()
    }) {
        TestingLibraryReact.render { CreateSecretPanel(partyId, dispatcher.func(), true) }
        actor.type(TestingLibraryReact.screen.getByLabelText("Description"), "Reports")
        val input = TestingLibraryReact.screen.getByLabelText("Expiration (UTC)") as HTMLInputElement
        input.value = "2000-06-15T13:45"
    } exercise {
        actor.click(TestingLibraryReact.screen.getByRole("button", RoleOptions("Create New Secret")))
    } verify {
        dispatcher.receivedActions.assertIsEqualTo(emptyList())
        TestingLibraryReact.screen.getByText("Choose a future UTC time or clear the expiration.")
    }

    @Test
    fun listExplainsSavedDeadlines() = asyncSetup(object {
        val secrets = listOf(
            stubSecret(),
            stubSecret().copy(expiresAt = Instant.parse("2000-06-15T13:45:00Z")),
            stubSecret().copy(expiresAt = Instant.parse("2099-06-15T13:45:30Z")),
        )
        val dispatcher = StubDispatcher()
    }) exercise {
        TestingLibraryReact.render { SecretView(stubPartyId(), secrets, dispatcher.func(), {}, true) }
    } verify {
        TestingLibraryReact.screen.getByText("No expiration")
        TestingLibraryReact.screen.getByText("Expired 2000-06-15 13:45:00 UTC")
        TestingLibraryReact.screen.getByText("Expires 2099-06-15 13:45:30 UTC")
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
        TestingLibraryReact.screen.queryByLabelText("Expiration (UTC)").assertIsEqualTo(null)
        dispatcher.receivedActions.assertIsEqualTo(listOf(CreateSecretCommand(partyId, "Reports", readOnly = true)))
    }

    @Test
    fun listedSecretsShowTheirSavedAccess() = asyncSetup(object {
        val partyId = stubPartyId()
        val dispatcher = StubDispatcher()
        val full = stubSecret().copy(description = "Automation", expiresAt = Instant.parse("2000-01-01T00:00:00Z"))
        val restricted = stubSecret().copy(description = "Reports", readOnly = true)
    }) exercise {
        TestingLibraryReact.render { SecretView(partyId, listOf(full, restricted), dispatcher.func(), {}) }
    } verify {
        val screen = TestingLibraryReact.screen
        screen.queryByText("Expired 2000-01-01 00:00:00 UTC").assertIsEqualTo(null)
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
