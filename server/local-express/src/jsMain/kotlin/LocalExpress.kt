import js.array.component1
import js.array.component2
import js.array.component3
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.await
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.js.JsPlainObject
import node.buffer.BufferEncoding
import node.buffer.NonSharedBuffer
import node.buffer.utf8
import node.events.EventListener
import node.events.EventType
import node.http.IncomingMessage
import node.http.STATUS_CODES
import node.http.ServerResponse
import node.http.createServer
import node.process.process
import node.stream.Duplex
import kotlin.js.Promise
import kotlin.uuid.Uuid

private const val UPGRADE_PORT = 3001

@JsPlainObject
internal external interface WebSocketServerOptions {
    val noServer: Boolean
}

@JsPlainObject
internal external interface ListeningLog {
    val message: String
    val port: Int
    val env: String?
}

external interface Application {
    val http: (IncomingMessage, ServerResponse<IncomingMessage>) -> Unit
    val connect: (IncomingMessage, ServerResponse<IncomingMessage>) -> Unit
    val message: (String, String) -> Promise<Unit>
    val notifyConnect: (String) -> Promise<Unit>
    val disconnect: (String) -> Promise<Unit>
}

@JsExport
fun start(createApplication: (deliver: (String, String) -> Boolean) -> Application) {
    LocalExpress(createApplication).listen()
}

private class LocalExpress(createApplication: (deliver: (String, String) -> Boolean) -> Application) {
    private val scope = MainScope()
    private val connections = mutableMapOf<String, WebSocket>()
    private val webSockets = WebSocketServer(WebSocketServerOptions(noServer = true))
    private val app = createApplication(::deliver)

    fun listen() {
        val port = process.env["PORT"]?.toIntOrNull() ?: 3000
        upgradeServer().listen(UPGRADE_PORT) {
            httpServer().listen(port) { signalReady(port) }
        }
    }

    private fun httpServer() = createServer<IncomingMessage, ServerResponse<IncomingMessage>> { request, response ->
        response.setHeader("X-Coupling-Runner", "express-local")
        app.http(request, response)
    }

    private fun upgradeServer() = createServer<IncomingMessage, ServerResponse<IncomingMessage>>().apply {
        upgradeEvent.addHandler { (request, socket, head) ->
            val destroy: () -> Unit = { socket.destroy() }
            socket.on(EventType("error"), EventListener(destroy))
            scope.launch {
                try {
                    upgrade(request, socket, head)
                } catch (error: Throwable) {
                    console.error("Local WebSocket upgrade failed", error)
                    reject(socket, 500)
                }
            }
        }
    }

    private fun signalReady(port: Int) {
        console.info(JSON.stringify(ListeningLog(message = "Express server listening", port = port, env = process.env["NODE_ENV"])))
        // process.send exists only under an IPC parent and must be called with process as its receiver.
        process.asDynamic().send?.call(process, "ready")
    }

    private fun deliver(connectionId: String, message: String): Boolean {
        val socket = connections[connectionId]?.takeIf { it.readyState == WebSocket.OPEN }
            ?: return false
        socket.send(message)
        return true
    }

    private suspend fun upgrade(request: IncomingMessage, socket: Duplex, head: NonSharedBuffer) {
        if (request.url.orEmpty().substringBefore('?') != "/api/websocket") return reject(socket, 404)
        val connectionId = Uuid.random().toString()
        request.asDynamic().connectionId = connectionId
        val status = authorize(request).await()
        if (status != 200) return reject(socket, status)
        var accepted = false
        try {
            if (!socket.destroyed) {
                webSockets.handleUpgrade(request, socket, head) { webSocket ->
                    startSession(connectionId, webSocket)
                    accepted = true
                }
            }
        } finally {
            if (!accepted) app.disconnect(connectionId).await()
        }
    }

    private fun authorize(request: IncomingMessage) = Promise { resolve, _ ->
        // Express finishes the authorization response here before ws writes the upgrade.
        val response = ServerResponse(request)
        response.asDynamic().end = {
            response.asDynamic().finished = true
            response.emit(EventType("finish"))
            resolve(response.statusCode.toInt())
            response
        }
        app.connect(request, response)
    }

    private fun startSession(connectionId: String, socket: WebSocket) {
        connections[connectionId] = socket
        val messages = Channel<String>(Channel.UNLIMITED)
        socket.on(
            EventType("message"),
            EventListener { data: Any? -> messages.trySend(data.unsafeCast<NonSharedBuffer>().toString(BufferEncoding.utf8)) },
        )
        socket.on(EventType("error"), EventListener(socket::close))
        val closeMessages: () -> Unit = { messages.close() }
        socket.once(EventType("close"), EventListener(closeMessages))
        scope.launch {
            try {
                app.notifyConnect(connectionId).await()
                for (message in messages) app.message(connectionId, message).await()
            } catch (error: Throwable) {
                console.error("Local WebSocket session failed", error)
                socket.close()
            } finally {
                messages.cancel()
                connections.remove(connectionId)
                endSession(connectionId)
            }
        }
    }

    private suspend fun endSession(connectionId: String) {
        try {
            app.disconnect(connectionId).await()
        } catch (error: Throwable) {
            console.error("Local WebSocket disconnect failed", error)
        }
    }

    private fun reject(socket: Duplex, status: Int) {
        if (!socket.destroyed) {
            socket.end("HTTP/1.1 $status ${STATUS_CODES[status]}\r\nConnection: close\r\nContent-Length: 0\r\n\r\n")
        }
    }
}
