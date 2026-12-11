package com.zegreatrob.coupling.client.components.party

import com.zegreatrob.coupling.action.VoidResult
import com.zegreatrob.coupling.action.party.SavePartyCommand
import com.zegreatrob.coupling.client.components.DescribedRoleOptions
import com.zegreatrob.coupling.client.components.DispatchFunc
import com.zegreatrob.coupling.client.components.StubDispatcher
import com.zegreatrob.coupling.client.components.TestRouter
import com.zegreatrob.coupling.client.components.accessibilityScreen
import com.zegreatrob.coupling.client.components.assertNotNull
import com.zegreatrob.coupling.model.party.PairingRule
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.stubmodel.stubPartyId
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.minassert.assertIsNotEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.testmints.setup
import com.zegreatrob.wrapper.testinglibrary.react.RoleOptions
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.act
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.fireEvent
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.render
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.screen
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.within
import com.zegreatrob.wrapper.testinglibrary.react.external.RenderOptions
import js.objects.unsafeJso
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.HTMLOptionElement
import react.Fragment
import react.ReactNode
import react.create
import react.router.RouterProvider
import react.router.createMemoryRouter
import kotlin.test.Test

class PartyConfigTest {

    @Test
    fun partyLinksIdentifyTheirPartyAndDestination() = setup(object {
        val first = PartyDetails(PartyId("first-party"), name = "First Party")
        val second = PartyDetails(PartyId("second-party"), name = "Second Party")
        val unnamed = PartyDetails(PartyId("unnamed-party"))
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyCard { party = first }
            PartyCard { party = second }
            PartyCard { party = unnamed }
        }
    } verify {
        screen.getByRole("link", RoleOptions(name = "First Party home page"))
            .getAttribute("href").assertIsEqualTo("/first-party/pairAssignments/current/")
        screen.getByRole("link", RoleOptions(name = "Second Party home page"))
            .getAttribute("href").assertIsEqualTo("/second-party/pairAssignments/current/")
        screen.getByRole("link", RoleOptions(name = "unnamed-party home page"))
            .getAttribute("href").assertIsEqualTo("/unnamed-party/pairAssignments/current/")
    }

    @Test
    fun newPartyCardsAreStaticPreviews() = setup(object {
        val expectedParty = PartyDetails(stubPartyId(), name = "Unsaved party")
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyConfigContent {
                party = expectedParty
                isNew = true
                onChange = {}
                onSave = {}
            }
        }
    } verify { result ->
        val cards = result.container.querySelectorAll("[data-party-id]")
        cards.length.assertIsEqualTo(2)
        repeat(cards.length) { index ->
            val card = cards.item(index) as org.w3c.dom.Element
            card.closest("a, button, [tabindex]").assertIsEqualTo(null)
            card.querySelector("a, button, input, select, textarea, [tabindex]").assertIsEqualTo(null)
        }
    }

    @Test
    fun savedPartyCardsLinkToTheirHomePage() = setup(object {
        val expectedParty = PartyDetails(PartyId("saved-party"))
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyConfigContent {
                party = expectedParty
                isNew = false
                onChange = {}
                onSave = {}
            }
        }
    } verify { result ->
        val cards = result.container.querySelectorAll("[data-party-id]")
        cards.length.assertIsEqualTo(2)
        repeat(cards.length) { index ->
            val card = cards.item(index) as org.w3c.dom.Element
            card.closest("a")?.getAttribute("href").assertIsEqualTo("/saved-party/pairAssignments/current/")
        }
    }

    @Test
    fun badgeSettingsDescribeGroupingAndPlayerAssignment() = setup(object {
        val expectedParty = PartyDetails(
            stubPartyId(),
            badgesEnabled = true,
            defaultBadgeName = "Navigator",
            alternateBadgeName = "Driver",
        )
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyConfigContent {
                party = expectedParty
                isNew = false
                onChange = {}
                onSave = {}
            }
        }
    } verify {
        (
            accessibilityScreen.getByRole(
                "checkbox",
                DescribedRoleOptions(
                    name = "Enable Badges",
                    description = "Advanced users only: this lets you divide your party into two groups.",
                ),
            ) as HTMLInputElement
            ).checked.assertIsEqualTo(expectedParty.badgesEnabled)
        accessibilityScreen.getByRole(
            "textbox",
            DescribedRoleOptions(
                name = "Default Badge Name",
                description = "The first badge a player can be given. " +
                    "When badges are enabled, existing players default to having this badge.",
            ),
        ).getAttribute("value").assertIsEqualTo(expectedParty.defaultBadgeName)
        accessibilityScreen.getByRole(
            "textbox",
            DescribedRoleOptions(
                name = "Alt Badge Name",
                description = "The other badge a player can be given. A player can only have one badge at a time.",
            ),
        ).getAttribute("value").assertIsEqualTo(expectedParty.alternateBadgeName)
    }

    @Test
    fun newPartyIdDescribesItsPermanentUrlEffect() = setup(object {
        val expectedParty = PartyDetails(stubPartyId())
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyConfigContent {
                party = expectedParty
                isNew = true
                onChange = {}
                onSave = {}
            }
        }
    } verify {
        accessibilityScreen.getByRole(
            "textbox",
            DescribedRoleOptions(
                name = "Unique Id",
                description = "This affects your party's URL. This is permanently assigned.",
            ),
        ).getAttribute("value").assertIsEqualTo(expectedParty.id.value.toString())
    }

    @Test
    fun willDefaultPartyThatIsMissingData() = asyncSetup(object {
        val party = PartyDetails(PartyId("1"), name = "1")
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyConfig(party = party, boost = null, isNew = false, dispatchFunc = DispatchFunc { {} })
        }
    } verify {
        within(screen.findByLabelText("Pairing Rule"))
            .getByRole("option", RoleOptions(selected = true))
            .let { it as? HTMLOptionElement }
            ?.label
            .assertIsEqualTo("Prefer Longest Time")
        screen.findByLabelText("Default Badge Name")
            .let { it as? HTMLInputElement }
            ?.value
            .assertIsEqualTo("Default")
        screen.findByLabelText("Alt Badge Name")
            .let { it as? HTMLInputElement }
            ?.value
            .assertIsEqualTo("Alternate")
    }

    @Test
    fun whenClickTheSaveButtonWillUseCouplingServiceToSaveTheParty() = asyncSetup(object {
        val party = PartyDetails(
            PartyId("1"),
            pairingRule = PairingRule.PreferDifferentBadge,
            defaultBadgeName = "def",
            alternateBadgeName = "alt",
            email = "email-y",
            name = "1",
        )
        val stubDispatcher = StubDispatcher.Channel()
    }) {
        render(
            RouterProvider.create {
                router = createMemoryRouter(
                    routes = arrayOf(
                        unsafeJso {
                            path = "/parties/"
                            element = ReactNode("Parties!")
                        },
                        unsafeJso {
                            path = "*"
                            element = Fragment.create {
                                PartyConfig(
                                    party = party,
                                    boost = null,
                                    isNew = false,
                                    dispatchFunc = stubDispatcher.func(),
                                )
                            }
                        },
                    ),
                )
            },
        )
    } exercise {
        fireEvent.submit(screen.findByRole("form"))
        act { stubDispatcher.onActionReturn(VoidResult.Accepted) }
    } verify { action ->
        action.assertIsEqualTo(SavePartyCommand(party))

        screen.getByText("Parties!")
            .assertNotNull()
    }

    @Test
    fun whenPartyIsNewWillSuggestIdAutomaticallyAndWillRetainIt() = asyncSetup(object {
        val party = PartyDetails(stubPartyId())
        val stubDispatcher = StubDispatcher()
    }) {
        render(RenderOptions(wrapper = TestRouter)) {
            PartyConfig(party = party, boost = null, isNew = true, dispatchFunc = stubDispatcher.func())
        }
    } exercise {
        screen.getByLabelText("Unique Id").let { it as? HTMLInputElement }?.value
            .also { act { fireEvent.submit(screen.getByRole("form")) } }
    } verify { automatedPartyId ->
        stubDispatcher.receivedActions
            .filterIsInstance<SavePartyCommand>()
            .first()
            .party.id.value.toString().run {
                assertIsNotEqualTo("")
                assertIsEqualTo(automatedPartyId)
            }
        screen.getByLabelText("Unique Id").let { it as? HTMLInputElement }?.value
            .assertIsEqualTo(automatedPartyId)
    }
}
