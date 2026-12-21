package com.zegreatrob.coupling.client

import com.apollographql.apollo.api.Query
import com.zegreatrob.coupling.client.components.CouplingImages
import com.zegreatrob.coupling.client.components.loadImages
import com.zegreatrob.coupling.client.gql.CurrentPairsPageQuery
import com.zegreatrob.coupling.client.pairassignments.CurrentPairsPage
import com.zegreatrob.coupling.client.routing.Commander
import com.zegreatrob.coupling.sdk.CouplingSdkDispatcher
import com.zegreatrob.coupling.sdk.gql.GqlQuery
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.action.ActionPipe
import com.zegreatrob.testmints.action.DispatcherPipeCannon
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.testinglibrary.react.RoleOptions
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.await
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.uuid.Uuid

class CurrentPairsAccessTest {
    private val originalImages = CouplingImages.images

    @BeforeTest
    fun loadPortraits() = loadImages()

    @AfterTest
    fun cleanUp() {
        cleanup()
        CouplingImages.images = originalImages
    }

    @Test
    fun missingPartyOffersRecoveryWithoutClaimingDenial() = asyncSetup() exercise {
        openParty(true) { CurrentPairsPageQuery.Data(null) }
    } verify {
        waitFor {
            document.querySelector("[role=alert] h1")?.textContent.assertIsEqualTo("We couldn’t open this party")
        }.await()
        val recovery = screen.getByRole("link", RoleOptions(name = "My parties"))
        recovery.getAttribute("href").assertIsEqualTo("/parties/")
        document.querySelector("progress").assertIsEqualTo(null)
        val dancer = document.querySelector(".party-dancers .rob")!!
        window.getComputedStyle(dancer).animationName.assertIsEqualTo("party-turn")
    }

    @Test
    fun failedRequestEndsLoadingAndAllowsPausingTheDance() = asyncSetup(object {
        val response = CompletableDeferred<CurrentPairsPageQuery.Data>()
        val actor = userEvent.setup()
    }) {
        openParty(true) { response.await() }
        screen.getByRole("progressbar", RoleOptions(name = "Loading page"))
        document.querySelector("[role=alert]").assertIsEqualTo(null)
    } exercise {
        response.completeExceptionally(IllegalStateException("private transport details"))
        waitFor { screen.getByRole("button", RoleOptions(name = "Pause motion")) }.await()
        actor.click(screen.getByRole("button", RoleOptions(name = "Pause motion"))).await()
    } verify {
        document.querySelector("progress").assertIsEqualTo(null)
        screen.getByRole("link", RoleOptions(name = "My parties"))
        document.body!!.textContent!!.contains("private transport details").assertIsEqualTo(false)
        screen.getByRole("button", RoleOptions(name = "Resume motion"))
        val dancer = document.querySelector(".party-dancers .rob")!!
        window.getComputedStyle(dancer).animationPlayState.assertIsEqualTo("paused")
    }

    @Test
    fun stableTransportFailureKeepsTheSharedFallback() = asyncSetup() exercise {
        openParty(false) { error("offline") }
    } verify {
        waitFor {
            document.querySelector("[role=alert]")?.textContent.assertIsEqualTo("Looks like an error happened.")
        }.await()
        screen.getByRole("link", RoleOptions(name = "Go back home")).getAttribute("href").assertIsEqualTo("/welcome")
    }

    @Test
    fun stableNullPartyKeepsExistingEmptyResult() = asyncSetup() exercise {
        openParty(false) { CurrentPairsPageQuery.Data(null) }
    } verify {
        waitFor { document.querySelector("progress").assertIsEqualTo(null) }.await()
        document.querySelector("[role=alert], a, .party-dancers").assertIsEqualTo(null)
    }

    private fun openParty(prerelease: Boolean, read: suspend () -> CurrentPairsPageQuery.Data) = renderNavigation {
        CurrentPairsPage {
            config = testClientConfig().copy(prereleaseMode = prerelease)
            pathParams = js("({partyId:'private-party'})")
            commander = object : Commander, GqlQuery.Dispatcher {
                override fun tracingCannon(traceId: Uuid) = DispatcherPipeCannon(unsafeCast<CouplingSdkDispatcher>(), ActionPipe)

                override suspend fun <D : Query.Data> perform(query: GqlQuery<D>): D = read().unsafeCast<D>()
            }
        }
    }
}
