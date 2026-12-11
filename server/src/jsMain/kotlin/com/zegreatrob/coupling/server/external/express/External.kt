package com.zegreatrob.coupling.server.external.express

import node.http.IncomingMessage
import node.http.Server
import node.http.ServerResponse

@JsModule("express")
@JsNonModule
external fun express(): Express

external interface Express {
    fun use(middlewareFunction: Handler)
    fun use(middlewareFunction: ErrorHandler)
    fun set(key: String, value: dynamic)
    fun get(key: String): dynamic
    fun listen(port: Int, function: () -> Unit): Server<IncomingMessage, ServerResponse<IncomingMessage>>
    fun get(path: String, function: Handler)
    fun all(path: String, function: Handler)
    fun use(path: String, router: Router)
    fun use(path: String, function: Handler)
    fun use(path: String, vararg function: Handler)
    fun post(path: String, vararg functions: Handler)
}

typealias Handler = (Request, Response, Next) -> Unit
typealias ErrorHandler = (dynamic, Request, Response, (dynamic) -> Unit) -> Unit
typealias Next = () -> Unit
