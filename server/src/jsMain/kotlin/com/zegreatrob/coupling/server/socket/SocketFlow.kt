package com.zegreatrob.coupling.server.socket

import com.zegreatrob.coupling.json.JsonMessage
import com.zegreatrob.coupling.json.fromJsonString
import com.zegreatrob.coupling.json.toModel
import com.zegreatrob.coupling.model.PairAssignmentAdjustmentMessage
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.party.SecretId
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
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.promise
import kotools.types.text.toNotBlankString
import kotlin.uuid.Uuid

private val logger = KotlinLogging.logger("SocketFlow")

internal fun socketConnectApp(
    communicator: SocketCommunicator? = null,
    onResult: suspend (Request, SocketConnectResult) -> Unit = { _, _ -> },
) = express().apply {
    middleware()
    use(jwtMiddleware { request -> request.query["token"] })
    use(userLoadingMiddleware())
    all("*path") { request, response, _ ->
        request.scope.launch {
            val status = try {
                val result = connectSocket(request, request.connectionId, communicator)
                onResult(request, result)
                when (result) {
                    SocketConnectResult.Unauthenticated -> 401
                    SocketConnectResult.Forbidden -> 403
                    SocketConnectResult.Connected -> 200
                }
            } catch (error: Exception) {
                logger.error(error) { "Socket connect failed" }
                403
            }
            response.sendStatus(status)
        }
    }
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
    val secretId = request.auth?.get("https://zegreatrob.com/secret-id")?.toString()?.let(::SecretId)
    val (connections, message) = dispatcher.perform(ConnectPartyUserCommand(partyId, connectionId, secretId)) ?: return SocketConnectResult.Forbidden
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

internal class SocketApplication(private val communicator: SocketCommunicator? = null) {
    fun message(connectionId: String, body: String?) = MainScope().promise {
        socketDispatcher(communicator).dispatchSocketMessage(connectionId, body)
    }

    fun notifyConnect(connectionId: String) = MainScope().promise {
        check(socketDispatcher(communicator).sendInitialSocketState(connectionId) == null)
    }

    fun disconnect(connectionId: String) = MainScope().promise {
        socketDispatcher(communicator).disconnectSocket(connectionId)
    }
}
