package com.zegreatrob.coupling.server.socket

import com.zegreatrob.coupling.server.action.SocketCommunicator
import com.zegreatrob.coupling.server.external.serverless.http.ServerlessResponse
import kotlin.js.Json
import kotlin.js.Promise

internal data class WebSocketHandlers(
    val connect: (Json, LocalSocketContext) -> Promise<ServerlessResponse>,
    val notifyConnect: (Json, LocalSocketContext) -> Promise<ServerlessResponse>,
    val message: (Json, LocalSocketContext) -> Promise<ServerlessResponse>,
    val disconnect: (Json, LocalSocketContext) -> Promise<ServerlessResponse>,
)

internal class LocalSocketContext(val communicator: SocketCommunicator)
