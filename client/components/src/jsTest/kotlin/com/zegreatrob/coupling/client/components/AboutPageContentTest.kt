package com.zegreatrob.coupling.client.components

import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.testmints.setup
import com.zegreatrob.wrapper.testinglibrary.react.RoleOptions
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.render
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.screen
import com.zegreatrob.wrapper.testinglibrary.react.external.RenderOptions
import js.objects.unsafeJso
import kotlinx.coroutines.await
import org.w3c.dom.Node
import react.Fragment
import react.ReactNode
import react.create
import react.router.RouterProvider
import react.router.createMemoryRouter
import kotlin.test.Test

class AboutPageContentTest {
    @Test
    fun givenVersionIsShownAfterThePlayerCards() = setup(object {
        val version = "1.1.974"
    }) exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            aboutPageContent {
                clientVersion = version
                +"Article content"
            }
        }
    } verify {
        val label = screen.getByText("Client $version")
        val lastCardName = screen.getByText("Autumn")
        (lastCardName.compareDocumentPosition(label).toInt() and Node.DOCUMENT_POSITION_FOLLOWING.toInt() != 0)
            .assertIsEqualTo(true, "Version follows the player cards")
    }

    @Test
    fun frameWithoutAVersionShowsNoVersionLabel() = setup() exercise {
        render(RenderOptions(wrapper = TestRouter)) {
            aboutPageContent { +"Demo content" }
        }
    } verify { result ->
        screen.getByText("Demo content")
        result.container.textContent?.contains("Client ").assertIsEqualTo(false)
    }

    @Test
    fun backNavigationIsOneNamedLinkToParties() = setup() exercise {
        render(RenderOptions(wrapper = TestRouter)) { aboutPageContent {} }
    } verify {
        val link = screen.getByRole("link", RoleOptions(name = "Back to Coupling!"))
        link.getAttribute("href").assertIsEqualTo("/parties")
        link.querySelector("button").assertIsEqualTo(null)
    }

    @Test
    fun tabAndEnterOnBackLinkNavigateToParties() = asyncSetup(object {
        val actor = userEvent.setup()
        val memoryRouter = createMemoryRouter(
            arrayOf(
                unsafeJso {
                    path = "/parties"
                    element = ReactNode("Parties!")
                },
                unsafeJso {
                    path = "*"
                    element = Fragment.create { aboutPageContent {} }
                },
            ),
        )
    }) {
        render(RouterProvider.create { router = memoryRouter })
    } exercise {
        actor.tab().await()
        actor.keyboard("{Enter}").await()
    } verify {
        memoryRouter.state.location.pathname.assertIsEqualTo("/parties")
    }
}
