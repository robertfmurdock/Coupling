package com.zegreatrob.coupling.server.socket

import com.zegreatrob.coupling.json.JsonMessage
import com.zegreatrob.coupling.json.fromJsonString
import com.zegreatrob.coupling.json.toModel
import com.zegreatrob.coupling.model.PairAssignmentAdjustmentMessage
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.user.UserDetails
import com.zegreatrob.coupling.model.user.UserId
import com.zegreatrob.coupling.server.CommandDispatcher
import com.zegreatrob.coupling.server.action.BroadcastAction
import com.zegreatrob.coupling.server.action.SocketCommunicator
import com.zegreatrob.coupling.server.action.connection.ConnectPartyUserCommand
import com.zegreatrob.coupling.server.action.connection.ConnectionsQuery
import com.zegreatrob.coupling.server.action.connection.DisconnectPartyUserCommand
import com.zegreatrob.coupling.server.action.connection.ReportDocCommand
import com.zegreatrob.coupling.server.commandDispatcher
import com.zegreatrob.coupling.server.express.route.jwtMiddleware
import com.zegreatrob.coupling.server.express.route.userLoadingMiddleware
import com.zegreatrob.coupling.server.external.express.Express
import com.zegreatrob.coupling.server.external.express.Request
import kotlinx.coroutines.CoroutineScope
import kotools.types.text.toNotBlankString
import kotlin.uuid.Uuid

fun Express.socketAuthentication() {
    use(jwtMiddleware { request -> request.query["token"] })
    use(userLoadingMiddleware())
}

suspend fun connectSocket(request: Request, connectionId: String, communicator: SocketCommunicator? = null): Boolean {
    val dispatcher = commandDispatcher(request.user, request.scope, request.traceId, communicator)
    val partyId = PartyId(request.query["partyId"].toString())
    val (connections, message) = dispatcher.perform(ConnectPartyUserCommand(partyId, connectionId)) ?: return false
    dispatcher.perform(BroadcastAction(connections.filterNot { it.connectionId == connectionId }, message))
    return true
}

suspend fun CommandDispatcher.dispatchSocketMessage(connectionId: String, body: String?) {
    val message = body?.fromJsonString<JsonMessage>()?.toModel()
    if (message is PairAssignmentAdjustmentMessage) {
        perform(ReportDocCommand(connectionId, message.currentPairAssignments))
            ?.let { (connections, update) -> perform(BroadcastAction(connections, update)) }
    }
}

suspend fun CommandDispatcher.sendInitialSocketState(connectionId: String): String? = perform(ConnectionsQuery(connectionId))
    ?.let { (_, message) -> sendMessageAndReturnIdWhenFail(connectionId, message) }

suspend fun CommandDispatcher.disconnectSocket(connectionId: String) {
    perform(DisconnectPartyUserCommand(connectionId))
        ?.let { (connections, message) -> perform(BroadcastAction(connections, message)) }
}

suspend fun CoroutineScope.socketDispatcher(communicator: SocketCommunicator? = null) = commandDispatcher(
    UserDetails(
        UserId("websocket".toNotBlankString().getOrThrow()),
        "websocket".toNotBlankString().getOrThrow(),
        connectedEmails = emptySet(),
        emptySet(),
        null,
        null,
    ),
    this,
    Uuid.random(),
    communicator,
)
