package com.zegreatrob.coupling.server.external.serverless.http

import kotlinx.js.JsPlainObject

@JsPlainObject
external interface ServerlessResponse {
    val statusCode: Int
}
