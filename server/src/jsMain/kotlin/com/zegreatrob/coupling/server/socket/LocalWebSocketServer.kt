package com.zegreatrob.coupling.server.socket

import com.zegreatrob.coupling.json.toJsonString
import com.zegreatrob.coupling.json.toSerializable
import com.zegreatrob.coupling.model.Message
import com.zegreatrob.coupling.server.action.SocketCommunicator
import com.zegreatrob.coupling.server.external.express.express
import com.zegreatrob.coupling.server.external.ws.WebSocket
import com.zegreatrob.coupling.server.external.ws.WebSocketServer
import com.zegreatrob.coupling.server.serverScope
import io.github.oshai.kotlinlogging.KotlinLogging
import js.array.component1
import js.array.component2
import js.array.component3
import kotlinx.coroutines.await
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import node.buffer.BufferEncoding
import node.buffer.NonSharedBuffer
import node.buffer.utf8
import node.events.EventListener
import node.events.EventType
import node.http.IncomingMessage
import node.querystring.parse
import node.stream.Duplex
import kotlin.js.Json
import kotlin.js.json
import kotlin.uuid.Uuid

internal class LocalWebSocketServer(private val handlers: WebSocketHandlers) : SocketCommunicator {
    private val logger = KotlinLogging.logger("LocalWebSocketServer")
    private val connections = mutableMapOf<String, WebSocket>()
    private val webSockets = WebSocketServer(json("noServer" to true))

    private val context = LocalSocketContext(this)

    fun listen() {
        val listener = express().listen(3001) {}
        listener.upgradeEvent.addHandler { (request, socket, head) ->
            socket.once("error") { socket.destroy() }
            val url = request.url.orEmpty()
            if (url.substringBefore('?') == "/api/websocket") {
                serverScope.launch { upgrade(request, socket, head, url) }
            } else {
                reject(socket, "404 Not Found")
            }
        }
    }

    private suspend fun upgrade(request: IncomingMessage, socket: Duplex, head: NonSharedBuffer, url: String) {
        val connectionId = Uuid.random().toString()
        val event = socketEvent(connectionId).apply {
            this["path"] = url.substringBefore('?')
            this["httpMethod"] = request.method
            this["headers"] = request.headers
            this["multiValueQueryStringParameters"] = parse(url.substringAfter('?', ""))
        }
        var connected = false
        var accepted = false
        try {
            if (socket.destroyed) return
            when (val status = handlers.connect(event, context).await().statusCode) {
                200 -> {
                    connected = true
                    if (!socket.destroyed) {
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
            if (connected && !accepted) handlers.disconnect(socketEvent(connectionId), context).await()
        }
    }

    private fun startSession(
        connectionId: String,
        socket: WebSocket,
    ) {
        val messages = Channel<String>(Channel.UNLIMITED)
        connections[connectionId] = socket
        socket.on(
            EventType("message"),
            EventListener { data: Any? -> messages.trySend(data.unsafeCast<NonSharedBuffer>().toString(BufferEncoding.utf8)) },
        )
        val closeMessages: () -> Unit = { messages.close() }
        socket.on(EventType("close"), EventListener(closeMessages))
        socket.on(EventType("error"), EventListener(socket::close))
        serverScope.launch {
            try {
                handlers.notifyConnect(socketEvent(connectionId), context).await()
                for (message in messages) {
                    handlers.message(socketEvent(connectionId, message), context).await()
                }
            } catch (error: Exception) {
                logger.error(error) { "Local WebSocket session failed" }
                socket.close()
            } finally {
                connections.remove(connectionId)
                handlers.disconnect(socketEvent(connectionId), context).await()
            }
        }
    }

    override suspend fun sendMessageAndReturnIdWhenFail(connectionId: String, message: Message): String? {
        val socket = connections[connectionId] ?: return connectionId
        if (socket.readyState != WebSocket.OPEN) return connectionId
        socket.send(message.toSerializable().toJsonString())
        return null
    }

    private fun reject(socket: Duplex, status: String) {
        if (!socket.destroyed) socket.end("HTTP/1.1 $status\r\nConnection: close\r\nContent-Length: 0\r\n\r\n")
    }
}

private fun socketEvent(connectionId: String, body: String? = null): Json = json(
    "requestContext" to json("connectionId" to connectionId),
    "body" to body,
)
