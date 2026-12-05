package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.pairassignmentdocument.SavePairAssignmentsCommand
import com.zegreatrob.coupling.action.pairassignmentdocument.fire
import com.zegreatrob.coupling.json.JsonMessage
import com.zegreatrob.coupling.json.fromJsonString
import com.zegreatrob.coupling.json.toModel
import com.zegreatrob.coupling.model.CouplingSocketMessage
import com.zegreatrob.coupling.model.Message
import com.zegreatrob.coupling.model.PairAssignmentAdjustmentMessage
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.sdk.gql.GqlQuery
import com.zegreatrob.coupling.sdk.schema.PartyDetailsAndListQuery
import com.zegreatrob.coupling.stubmodel.stubPairAssignmentDoc
import com.zegreatrob.coupling.stubmodel.stubPartyDetails
import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.url
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

private const val SANDBOX_URL = "https://sandbox.coupling.zegreatrob.com"
private const val SOCKET_URL = "wss://socket.sandbox.coupling.zegreatrob.com/"

fun main() {
    MainScope().launch {
        runCatching { withTimeout(90.seconds) { verifySandbox() } }
            .onFailure {
                // A network exception can contain the authenticated socket URL.
                println("Sandbox smoke failed. See the last verification step above.")
                process.exitCode = 1
            }
    }
}

private suspend fun verifySandbox() {
    println("Authenticating the sandbox fixture")
    val token = generateAccessToken(PRIMARY_AUTHORIZED_USERNAME, primaryTestPassword, "$SANDBOX_URL/api")
    check(token.isNotBlank())
    val sdk = authorizedSdk(token, SANDBOX_URL)
    val template = stubPartyDetails().copy(name = "Sandbox WebSocket smoke")
    val sockets = HttpClient(Js) { install(WebSockets) }
    try {
        val partyId = sdk.withDisposableParty(template) { party ->
            println("Verifying authenticated party readback")
            val saved = sdk.fire(GqlQuery(PartyDetailsAndListQuery(party.id)))
            check(saved?.party?.partyDetails?.name == party.name)

            println("Verifying initial presence")
            val first = sockets.openSocket(party.id, token)
            first.awaitPresence(1)
            val second = sockets.openSocket(party.id, token)
            first.awaitPresence(2)
            second.awaitPresence(2)

            println("Verifying pair assignment broadcast")
            val pairing = stubPairAssignmentDoc().copy(discordMessageId = null, slackMessageId = null)
            sdk.fire(SavePairAssignmentsCommand(party.id, pairing))
            first.awaitMessage { it is PairAssignmentAdjustmentMessage && it.currentPairAssignments.id == pairing.id }
            second.awaitMessage { it is PairAssignmentAdjustmentMessage && it.currentPairAssignments.id == pairing.id }

            println("Verifying disconnect and reconnect")
            second.close()
            first.awaitPresence(1)
            val reconnected = sockets.openSocket(party.id, token)
            first.awaitPresence(2)
            reconnected.awaitPresence(2)
            first.close()
            reconnected.close()
            party.id
        }
        println("Verifying disposable party cleanup")
        val removed = checkNotNull(sdk.fire(GqlQuery(PartyDetailsAndListQuery(partyId))))
        check(removed.party == null)
        println("Sandbox WebSocket smoke passed")
    } finally {
        sockets.coroutineContext.cancel()
        sockets.close()
    }
}

private suspend fun HttpClient.openSocket(partyId: PartyId, token: String) = webSocketSession {
    url(SOCKET_URL)
    url.parameters.append("partyId", partyId.value.toString())
    url.parameters.append("token", token)
}

private suspend fun DefaultClientWebSocketSession.awaitPresence(count: Int) = awaitMessage {
    it is CouplingSocketMessage && it.text == "Users viewing this page: $count"
}

private suspend fun DefaultClientWebSocketSession.awaitMessage(matches: (Message) -> Boolean) {
    withTimeout(15.seconds) {
        while (true) {
            val frame = incoming.receive()
            if (frame is Frame.Text && matches(frame.readText().fromJsonString<JsonMessage>().toModel())) break
        }
    }
}
