package com.zegreatrob.coupling.sdk

import com.zegreatrob.coupling.action.pairassignmentdocument.SavePairAssignmentsCommand
import com.zegreatrob.coupling.action.pairassignmentdocument.fire
import com.zegreatrob.coupling.action.party.DeletePartyCommand
import com.zegreatrob.coupling.action.party.SavePartyCommand
import com.zegreatrob.coupling.action.party.fire
import com.zegreatrob.coupling.action.secret.CreateSecretCommand
import com.zegreatrob.coupling.action.secret.fire
import com.zegreatrob.coupling.json.JsonCouplingSocketMessage
import com.zegreatrob.coupling.json.JsonMessage
import com.zegreatrob.coupling.json.fromJsonString
import com.zegreatrob.coupling.json.toJsonString
import com.zegreatrob.coupling.json.toModel
import com.zegreatrob.coupling.json.toSerializable
import com.zegreatrob.coupling.model.CouplingSocketMessage
import com.zegreatrob.coupling.model.Message
import com.zegreatrob.coupling.model.PairAssignmentAdjustmentMessage
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer
import com.zegreatrob.coupling.stubmodel.stubPairAssignmentDoc
import com.zegreatrob.coupling.stubmodel.stubPartyDetails
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.action.ActionCannon
import com.zegreatrob.testmints.action.DispatcherPipeCannon
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.url
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotools.types.text.toNotBlankString
import kotlin.test.Test

private const val SOCKET_HOST = "socket.localhost"

class WebsocketTest {

    private open class SocketContext(context: SdkContext) : SdkContext by context {
        val party = stubPartyDetails()
        val sockets = mutableListOf<DefaultClientWebSocketSession>()

        suspend fun openSocket(user: ActionCannon<CouplingSdkDispatcher> = sdk) = couplingSocketSession(user, party.id).also(sockets::add)

        suspend fun cleanUp(owner: ActionCannon<CouplingSdkDispatcher> = sdk) {
            sockets.forEach { it.close() }
            owner.fire(DeletePartyCommand(party.id))
        }
    }

    @Test
    fun whenOnlyOneConnectionWillReturnCountOfOne() = asyncSetup.with(::SocketContext) {
        sdk.fire(SavePartyCommand(party))
    } exercise {
        openSocket().nextCouplingMessage()
    } verifyAnd { message ->
        message.assertIsEqualTo(presence(1, username))
    } teardown {
        cleanUp()
    }

    @Test
    fun whenMultipleConnectionsWillReturnTheTotalCount() = asyncSetup.with(::SocketContext) {
        sdk.fire(SavePartyCommand(party))
        repeat(2) { openSocket().alsoWaitForFirstFrame() }
    } exercise {
        openSocket().nextCouplingMessage()
    } verifyAnd { thirdSocketMessage ->
        thirdSocketMessage.assertIsEqualTo(presence(3, username))
    } teardown {
        cleanUp()
    }

    @Test
    fun whenNewConnectionIsOpenExistingConnectionsReceiveMessage() = asyncSetup.with(::SocketContext) {
        sdk.fire(SavePartyCommand(party))
        openSocket().alsoWaitForFirstFrame()
    } exercise {
        openSocket()
    } verifyAnd {
        sockets.first().nextCouplingMessage()
            .assertIsEqualTo(presence(2, username))
    } teardown {
        cleanUp()
    }

    @Test
    fun whenPairsAreSavedWillSendMessageToClients() = asyncSetup.with({
        object : SocketContext(it) {
            val expectedPairDoc = stubPairAssignmentDoc()
        }
    }) {
        sdk.fire(SavePartyCommand(party))
        openSocket().alsoWaitForFirstFrame()
    } exercise {
        sdk.fire(SavePairAssignmentsCommand(party.id, expectedPairDoc))
    } verifyAnd {
        sockets.first().nextText()?.toMessage()
            .assertIsEqualTo(PairAssignmentAdjustmentMessage(expectedPairDoc))
    } teardown {
        cleanUp()
    }

    @Test
    fun whenConnectionClosesOtherConnectionsGetMessageWithNewCount() = asyncSetup.with(::SocketContext) {
        sdk.fire(SavePartyCommand(party))
        repeat(2) { openSocket().alsoWaitForFirstFrame() }
    } exercise {
        sockets.first().close()
    } verifyAnd {
        sockets.last().nextCouplingMessage()
            .assertIsEqualTo(presence(1, username))
    } teardown {
        cleanUp()
    }

    @Test
    fun whenNotAuthenticatedTheUpgradeDoesNotCreatePresence() = asyncSetup.with(::SocketContext) {
        sdk.fire(SavePartyCommand(party))
    } exercise {
        val rejected = runCatching {
            generalPurposeClient.webSocketSession {
                url("wss://$SOCKET_HOST/api/websocket?partyId=${party.id.value}")
            }.close()
        }
        rejected.isFailure to openSocket().nextCouplingMessage()
    } verifyAnd { (rejected, presence) ->
        rejected.assertIsEqualTo(true)
        presence.assertIsEqualTo(presence(1, username))
    } teardown {
        cleanUp()
    }

    @Test
    fun whenAClientSendsPairAssignmentsAnotherClientReceivesThem() = asyncSetup.with({
        object : SocketContext(it) {
            val document = stubPairAssignmentDoc()
        }
    }) {
        sdk.fire(SavePartyCommand(party))
        repeat(2) { openSocket().alsoWaitForFirstFrame() }
    } exercise {
        sockets.first().send(Frame.Text(PairAssignmentAdjustmentMessage(document).toSerializable().toJsonString()))
    } verifyAnd {
        sockets.last().nextCouplingMessage()
            ?.currentPairAssignments
            .assertIsEqualTo(document)
    } teardown {
        cleanUp()
    }

    @Test
    fun readOnlySecretCannotJoinPartyPresence() = asyncSetup.with({
        object : SocketContext(it) {
            lateinit var token: String
        }
    }) {
        sdk.fire(SavePartyCommand(party))
        token = sdk.fire(CreateSecretCommand(party.id, "reporting", readOnly = true))!!.second
    } exercise {
        runCatching { couplingSocketSession(token, party.id).also(sockets::add) }
    } verifyAnd { result ->
        result.isFailure.assertIsEqualTo(true)
        openSocket().nextCouplingMessage().assertIsEqualTo(presence(1, username))
    } teardown {
        cleanUp()
    }

    @Test
    fun whenNotAuthorizedForThePartyWillNotTalkToYou() = asyncSetup.with({
        object : SocketContext(it) {
            suspend fun owner() = altAuthorizedSdkDeferred.await()
        }
    }) {
        owner().fire(SavePartyCommand(party))
    } exercise {
        runCatching { openSocket() }
    } verifyAnd { result ->
        result.isFailure.assertIsEqualTo(true)
        openSocket(owner()).nextCouplingMessage()
            .assertIsEqualTo(presence(1, ALT_AUTHORIZED_USER_EMAIL))
    } teardown {
        cleanUp(owner())
    }

    @Test
    fun willNotCrashWhenGoingToNonExistingSocketLocation() = asyncSetup.with(::SocketContext) {
        sdk.fire(SavePartyCommand(party))
    } exercise {
        runCatching { generalPurposeClient.webSocketSession { url("wss://$SOCKET_HOST/api/404WTF") }.close() }
    } verifyAnd { result ->
        result.isFailure.assertIsEqualTo(true)
        openSocket().nextCouplingMessage()
            .assertIsEqualTo(presence(1, username))
    } teardown {
        cleanUp()
    }

    @Test
    fun whenSocketIsImmediatelyClosedDoesNotCrashServer() = asyncSetup.with(::SocketContext) {
        sdk.fire(SavePartyCommand(party))
    } exercise {
        openSocket().close()
    } verifyAnd {
        openSocket().awaitPresence(presence(1, username))
            .assertIsEqualTo(presence(1, username))
    } teardown {
        cleanUp()
    }
}

private suspend fun couplingSocketSession(
    user: ActionCannon<CouplingSdkDispatcher>,
    partyId: PartyId,
): DefaultClientWebSocketSession {
    val token = ((user as DispatcherPipeCannon).dispatcher as KtorCouplingSdkDispatcher).getIdTokenFunc()
    return couplingSocketSession(token, partyId)
}

private suspend fun couplingSocketSession(token: String, partyId: PartyId): DefaultClientWebSocketSession = generalPurposeClient.webSocketSession {
    url("wss://$SOCKET_HOST/api/websocket?partyId=${partyId.value}&token=$token")
}

private suspend fun DefaultClientWebSocketSession.nextText() = withTimeout(2_000) {
    (incoming.receive() as? Frame.Text)?.readText()
}

private suspend fun DefaultClientWebSocketSession.nextCouplingMessage() = nextText()?.toCouplingServerMessage()

private suspend fun DefaultClientWebSocketSession.awaitPresence(expected: CouplingSocketMessage): CouplingSocketMessage? {
    var latest: CouplingSocketMessage? = null
    withTimeoutOrNull(2_000) {
        while (latest != expected) latest = (incoming.receive() as? Frame.Text)?.readText()?.toCouplingServerMessage()
    }
    return latest
}

private suspend fun DefaultClientWebSocketSession.alsoWaitForFirstFrame() = also { nextText() }

private fun presence(count: Int, email: String) = CouplingSocketMessage(
    "Users viewing this page: $count",
    expectedOnlinePlayerList(email).toSet(),
)

private fun String.toCouplingServerMessage(): CouplingSocketMessage = fromJsonString<JsonCouplingSocketMessage>().toModel()

fun String.toMessage(): Message = fromJsonString<JsonMessage>().toModel()

private fun expectedOnlinePlayerList(email: String) = listOf(
    defaultPlayer.copy(
        id = PlayerId("-1".toNotBlankString().getOrThrow()),
        name = email.substringBefore("@"),
        email = email,
    ),
)
