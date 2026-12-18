package com.zegreatrob.coupling.server

import com.zegreatrob.coupling.logging.JsonFormatter
import com.zegreatrob.coupling.server.action.SocketCommunicator
import com.zegreatrob.coupling.server.express.middleware.middleware
import com.zegreatrob.coupling.server.express.route.routes
import com.zegreatrob.coupling.server.external.express.express
import io.github.oshai.kotlinlogging.KotlinLoggingConfiguration
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.plus

val serverScope = MainScope() + CoroutineName("Server")

internal fun buildApp(communicator: SocketCommunicator? = null) = express().apply {
    if (communicator != null) {
        use { request, _, next ->
            request.asDynamic().socketCommunicator = communicator
            next()
        }
    }
    middleware(allowReadOnly = true)
    routes()
}

fun main() {
    val logging = KotlinLoggingConfiguration.direct
    logging.formatter = JsonFormatter.withStructuredFields(logging.formatter)
}
