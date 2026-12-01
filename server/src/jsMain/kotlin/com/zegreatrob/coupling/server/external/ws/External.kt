@file:JsModule("ws")

package com.zegreatrob.coupling.server.external.ws

import node.buffer.NonSharedBuffer
import node.events.EventEmitter
import node.http.IncomingMessage
import node.stream.Duplex
import kotlin.js.Json

internal external class WebSocketServer(options: Json) {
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
