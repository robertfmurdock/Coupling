@file:JsModule("ws")

import node.buffer.NonSharedBuffer
import node.events.EventEmitter
import node.http.IncomingMessage
import node.stream.Duplex

internal external class WebSocketServer(options: WebSocketServerOptions) {
    fun handleUpgrade(request: IncomingMessage, socket: Duplex, head: NonSharedBuffer, callback: (WebSocket) -> Unit)
}

internal external class WebSocket : EventEmitter {
    val readyState: Int

    fun send(message: String)
    fun close()

    companion object {
        val OPEN: Int
    }
}
