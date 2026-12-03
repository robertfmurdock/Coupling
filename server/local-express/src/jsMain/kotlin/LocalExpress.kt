import kotlinx.coroutines.MainScope
import kotlinx.coroutines.await
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.js.Promise
import kotlin.js.json
import kotlin.uuid.Uuid

@JsModule("node:http")
private external object Http {
    val STATUS_CODES: dynamic
    fun createServer(handler: ((dynamic, dynamic) -> Unit) = definedExternally): dynamic
    class ServerResponse(request: dynamic)
}

@JsModule("ws")
private external object Ws {
    class WebSocket {
        val readyState: Int
        fun send(message: String)
        fun close()
        fun on(event: String, listener: (dynamic) -> Unit)
        fun once(event: String, listener: () -> Unit)

        companion object {
            val OPEN: Int
        }
    }

    class WebSocketServer(options: dynamic) {
        fun handleUpgrade(request: dynamic, socket: dynamic, head: dynamic, callback: (WebSocket) -> Unit)
    }
}

private external interface Application {
    fun http(request: dynamic, response: dynamic)
    fun connect(request: dynamic, response: dynamic)
    fun message(connectionId: String, message: String): Promise<Unit>
    fun notifyConnect(connectionId: String): Promise<Unit>
    fun disconnect(connectionId: String): Promise<Unit>
}

@JsExport
fun start(createApplication: ((String, String) -> Boolean) -> dynamic) {
    LocalExpress(createApplication).listen()
}

private class LocalExpress(createApplication: ((String, String) -> Boolean) -> dynamic) {
    private val scope = MainScope()
    private val connections = mutableMapOf<String, Ws.WebSocket>()
    private val webSockets = Ws.WebSocketServer(json("noServer" to true))
    private val app = createApplication(::deliver).unsafeCast<Application>()

    fun listen() {
        val process: dynamic = js("process")
        val port = (process.env.PORT as String?)?.toIntOrNull() ?: 3000
        val http = Http.createServer { request, response ->
            response.setHeader("X-Coupling-Runner", "express-local")
            app.http(request, response)
        }
        val upgrades = Http.createServer()
        val onUpgrade: (dynamic, dynamic, dynamic) -> Unit = { request, socket, head ->
            val destroy: () -> Unit = { socket.destroy() }
            socket.on("error", destroy)
            scope.launch {
                try {
                    upgrade(request, socket, head)
                } catch (error: Throwable) {
                    console.error("Local WebSocket upgrade failed", error)
                    reject(socket, 500)
                }
            }
        }
        upgrades.on("upgrade", onUpgrade)
        val ready: () -> Unit = {
            console.info(JSON.stringify(json("message" to "Express server listening", "port" to port, "env" to process.env.NODE_ENV)))
            if (process.send != null) process.send("ready")
        }
        val startHttp: () -> Unit = { http.listen(port, ready) }
        upgrades.listen(3001, startHttp)
    }

    private fun deliver(connectionId: String, message: String): Boolean {
        val socket = connections[connectionId] ?: return false
        if (socket.readyState != Ws.WebSocket.OPEN) return false
        socket.send(message)
        return true
    }

    private suspend fun upgrade(request: dynamic, socket: dynamic, head: dynamic) {
        if ((request.url as String?).orEmpty().substringBefore('?') != "/api/websocket") {
            reject(socket, 404)
            return
        }
        val connectionId = Uuid.random().toString()
        request.connectionId = connectionId
        val status = authorize(request).await()
        if (status != 200) {
            reject(socket, status)
            return
        }
        var accepted = false
        try {
            if (socket.destroyed != true) {
                webSockets.handleUpgrade(request, socket, head) { webSocket ->
                    startSession(connectionId, webSocket)
                    accepted = true
                }
            }
        } finally {
            if (!accepted) app.disconnect(connectionId).await()
        }
    }

    private fun authorize(request: dynamic) = Promise<Int> { resolve, _ ->
        // Express finishes the authorization response here before ws writes the upgrade.
        val response = Http.ServerResponse(request).asDynamic()
        val end: () -> dynamic = {
            response.finished = true
            response.emit("finish")
            resolve(response.statusCode.unsafeCast<Int>())
            response
        }
        response.end = end
        app.connect(request, response)
    }

    private fun startSession(connectionId: String, socket: Ws.WebSocket) {
        connections[connectionId] = socket
        val messages = Channel<String>(Channel.UNLIMITED)
        socket.on("message") { data -> messages.trySend(data.toString("utf8").unsafeCast<String>()) }
        socket.on("error") { socket.close() }
        socket.once("close") { messages.close() }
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
                try {
                    app.disconnect(connectionId).await()
                } catch (error: Throwable) {
                    console.error("Local WebSocket disconnect failed", error)
                }
            }
        }
    }

    private fun reject(socket: dynamic, status: Int) {
        if (socket.destroyed != true) {
            socket.end("HTTP/1.1 $status ${Http.STATUS_CODES[status]}\r\nConnection: close\r\nContent-Length: 0\r\n\r\n")
        }
    }
}
