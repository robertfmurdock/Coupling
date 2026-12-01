package com.zegreatrob.coupling.server.socket

import com.zegreatrob.coupling.json.toJsonString
import com.zegreatrob.coupling.json.toSerializable
import com.zegreatrob.coupling.model.Message
import com.zegreatrob.coupling.server.CommandDispatcher
import com.zegreatrob.coupling.server.action.SocketCommunicator
import com.zegreatrob.coupling.server.external.express.Request
import com.zegreatrob.coupling.server.external.express.Response
import com.zegreatrob.coupling.server.external.express.express
import com.zegreatrob.coupling.server.serverScope
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.js.json
import kotlin.uuid.Uuid

internal class LocalWebSocketServer : SocketCommunicator {
    private val logger = KotlinLogging.logger("LocalWebSocketServer")
    private val connections = mutableMapOf<String, LocalWebSockets.WebSocket>()
    private val webSockets = LocalWebSockets.WebSocketServer(json("noServer" to true))

    // Node owns the upgrade response. The Express response only lets middleware read the request.
    private val connectApp = socketConnectApp(httpResponse = false)

    fun listen() {
        val listener = express().listen(3001) {}
        listener.on("upgrade") { request: Request, socket: dynamic, head: dynamic ->
            socket.once("error") { _: dynamic -> socket.destroy() }
            authenticateUpgrade(request, socket, head)
        }
    }

    private fun authenticateUpgrade(request: Request, socket: dynamic, head: dynamic) {
        if (request.url.substringBefore('?') != "/api/websocket") {
            reject(socket, "404 Not Found")
            return
        }
        // Express applies the shared authentication middleware without writing an HTTP response.
        connectApp.handle(request, LocalNodeHttp.ServerResponse(request).unsafeCast<Response>()) { error ->
            if (error != null) {
                reject(socket, "401 Unauthorized")
            } else {
                serverScope.launch { upgrade(request, socket, head) }
            }
        }
    }

    private suspend fun upgrade(request: Request, socket: dynamic, head: dynamic) {
        val connectionId = Uuid.random().toString()
        var connected = false
        var accepted = false
        try {
            if (socket.destroyed == true) return
            when (connectSocket(request, connectionId, this)) {
                SocketConnectResult.Unauthenticated -> reject(socket, "401 Unauthorized")

                SocketConnectResult.Forbidden -> reject(socket, "403 Forbidden")

                SocketConnectResult.Connected -> {
                    connected = true
                    val dispatcher = serverScope.socketDispatcher(this)
                    if (socket.destroyed != true) {
                        webSockets.handleUpgrade(request, socket, head) { webSocket ->
                            startSession(connectionId, webSocket, dispatcher)
                            accepted = true
                        }
                    }
                }
            }
        } catch (error: Exception) {
            logger.error(error) { "Local WebSocket upgrade failed" }
            reject(socket, "500 Internal Server Error")
        } finally {
            if (connected && !accepted) serverScope.socketDispatcher(this).disconnectSocket(connectionId)
        }
    }

    private fun startSession(
        connectionId: String,
        socket: LocalWebSockets.WebSocket,
        dispatcher: CommandDispatcher,
    ) {
        val messages = Channel<String>(Channel.UNLIMITED)
        connections[connectionId] = socket
        socket.onMessage("message") { data -> messages.trySend(data.toString("utf8")) }
        socket.onClose("close") { messages.close() }
        socket.onError("error") { socket.close() }
        serverScope.launch {
            try {
                dispatcher.sendInitialSocketState(connectionId)
                for (message in messages) dispatcher.dispatchSocketMessage(connectionId, message)
            } catch (error: Exception) {
                logger.error(error) { "Local WebSocket session failed" }
                socket.close()
            } finally {
                connections.remove(connectionId)
                dispatcher.disconnectSocket(connectionId)
            }
        }
    }

    override suspend fun sendMessageAndReturnIdWhenFail(connectionId: String, message: Message): String? {
        val socket = connections[connectionId] ?: return connectionId
        if (socket.readyState != 1) return connectionId
        socket.send(message.toSerializable().toJsonString())
        return null
    }

    private fun reject(socket: dynamic, status: String) {
        if (socket.destroyed != true) socket.end("HTTP/1.1 $status\r\nConnection: close\r\nContent-Length: 0\r\n\r\n")
    }
}

@JsModule("node:http")
private external object LocalNodeHttp {
    class ServerResponse(request: Request)
}

@JsModule("ws")
private external object LocalWebSockets {
    class WebSocketServer(options: kotlin.js.Json) {
        fun handleUpgrade(request: Request, socket: dynamic, head: dynamic, callback: (WebSocket) -> Unit)
    }

    interface WebSocket {
        val readyState: Int

        @JsName("on")
        fun onMessage(event: String, listener: (Buffer) -> Unit)

        @JsName("on")
        fun onClose(event: String, listener: () -> Unit)

        @JsName("on")
        fun onError(event: String, listener: () -> Unit)

        fun send(message: String)
        fun close()
    }

    interface Buffer {
        fun toString(encoding: String): String
    }
}
