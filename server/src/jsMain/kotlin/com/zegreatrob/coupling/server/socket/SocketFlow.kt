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
import com.zegreatrob.coupling.server.express.middleware.middleware
import com.zegreatrob.coupling.server.express.route.jwtMiddleware
import com.zegreatrob.coupling.server.express.route.userLoadingMiddleware
import com.zegreatrob.coupling.server.external.express.Request
import com.zegreatrob.coupling.server.external.express.express
import kotlinx.coroutines.CoroutineScope
import kotools.types.text.toNotBlankString
import kotlin.uuid.Uuid

internal fun socketConnectApp(httpResponse: Boolean = true) = express().apply {
    middleware(httpResponse)
    use(jwtMiddleware { request -> request.query["token"] })
    use(userLoadingMiddleware())
}

internal enum class SocketConnectResult {
    Unauthenticated,
    Forbidden,
    Connected,
}

internal suspend fun connectSocket(request: Request, connectionId: String, communicator: SocketCommunicator? = null): SocketConnectResult {
    if (request.isAuthenticated != true) return SocketConnectResult.Unauthenticated
    val dispatcher = commandDispatcher(request.user, request.scope, request.traceId, communicator)
    val partyId = PartyId(request.query["partyId"].toString())
    val (connections, message) = dispatcher.perform(ConnectPartyUserCommand(partyId, connectionId)) ?: return SocketConnectResult.Forbidden
    dispatcher.perform(BroadcastAction(connections.filterNot { it.connectionId == connectionId }, message))
    return SocketConnectResult.Connected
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
