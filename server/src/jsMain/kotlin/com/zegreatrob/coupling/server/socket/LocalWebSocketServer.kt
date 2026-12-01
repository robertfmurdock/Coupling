package com.zegreatrob.coupling.server.socket

import com.zegreatrob.coupling.json.toJsonString
import com.zegreatrob.coupling.json.toSerializable
import com.zegreatrob.coupling.model.Message
import com.zegreatrob.coupling.server.action.SocketCommunicator
import com.zegreatrob.coupling.server.external.express.Request
import com.zegreatrob.coupling.server.external.express.express
import com.zegreatrob.coupling.server.serverScope
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.await
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import notifyConnect
import serverlessSocketConnect
import serverlessSocketDisconnect
import serverlessSocketMessage
import kotlin.js.Json
import kotlin.js.Promise
import kotlin.js.json
import kotlin.uuid.Uuid

internal class LocalWebSocketServer : SocketCommunicator {
    private val logger = KotlinLogging.logger("LocalWebSocketServer")
    private val connections = mutableMapOf<String, LocalWebSockets.WebSocket>()
    private val webSockets = LocalWebSockets.WebSocketServer(json("noServer" to true))

    private val context = LocalSocketContext(this)

    fun listen() {
        val listener = express().listen(3001) {}
        listener.on("upgrade") { request: Request, socket: dynamic, head: dynamic ->
            socket.once("error") { _: dynamic -> socket.destroy() }
            if (request.url.substringBefore('?') == "/api/websocket") {
                serverScope.launch { upgrade(request, socket, head) }
            } else {
                reject(socket, "404 Not Found")
            }
        }
    }

    private suspend fun upgrade(request: Request, socket: dynamic, head: dynamic) {
        val connectionId = Uuid.random().toString()
        val event = socketEvent(connectionId).apply {
            this["path"] = request.url.substringBefore('?')
            this["httpMethod"] = request.method
            this["headers"] = request.asDynamic().headers
            this["multiValueQueryStringParameters"] = LocalQueryString.parse(request.url.substringAfter('?', ""))
        }
        var connected = false
        var accepted = false
        try {
            if (socket.destroyed == true) return
            val response = serverlessSocketConnect(event, context).unsafeCast<Promise<dynamic>>().await()
            when (val status = response.statusCode.unsafeCast<Int>()) {
                200 -> {
                    connected = true
                    if (socket.destroyed != true) {
                        webSockets.handleUpgrade(request, socket, head) { webSocket ->
                            startSession(connectionId, webSocket)
                            accepted = true
                        }
                    }
                }

                401 -> reject(socket, "401 Unauthorized")

                403 -> reject(socket, "403 Forbidden")

                else -> {
                    logger.error { "Socket connect handler returned status $status" }
                    reject(socket, "500 Internal Server Error")
                }
            }
        } catch (error: Exception) {
            logger.error(error) { "Local WebSocket upgrade failed" }
            reject(socket, "500 Internal Server Error")
        } finally {
            if (connected && !accepted) serverlessSocketDisconnect(socketEvent(connectionId), context).await()
        }
    }

    private fun startSession(
        connectionId: String,
        socket: LocalWebSockets.WebSocket,
    ) {
        val messages = Channel<String>(Channel.UNLIMITED)
        connections[connectionId] = socket
        socket.onMessage("message") { data -> messages.trySend(data.toString("utf8")) }
        socket.onClose("close") { messages.close() }
        socket.onError("error") { socket.close() }
        serverScope.launch {
            try {
                notifyConnect(socketEvent(connectionId), context).await()
                for (message in messages) {
                    serverlessSocketMessage(socketEvent(connectionId, message), context).await()
                }
            } catch (error: Exception) {
                logger.error(error) { "Local WebSocket session failed" }
                socket.close()
            } finally {
                connections.remove(connectionId)
                serverlessSocketDisconnect(socketEvent(connectionId), context).await()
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

internal class LocalSocketContext(val communicator: SocketCommunicator)

private fun socketEvent(connectionId: String, body: String? = null): Json = json(
    "requestContext" to json("connectionId" to connectionId),
    "body" to body,
)

@JsModule("node:querystring")
private external object LocalQueryString {
    fun parse(query: String): dynamic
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
