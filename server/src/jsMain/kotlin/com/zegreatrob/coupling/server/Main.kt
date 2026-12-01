package com.zegreatrob.coupling.server

import com.zegreatrob.coupling.logging.JsonFormatter
import com.zegreatrob.coupling.server.express.Config
import com.zegreatrob.coupling.server.express.env
import com.zegreatrob.coupling.server.express.middleware.middleware
import com.zegreatrob.coupling.server.express.port
import com.zegreatrob.coupling.server.express.route.routes
import com.zegreatrob.coupling.server.external.express.Express
import com.zegreatrob.coupling.server.external.express.express
import com.zegreatrob.coupling.server.socket.LocalWebSocketServer
import com.zegreatrob.coupling.server.socket.WebSocketHandlers
import io.github.oshai.kotlinlogging.KotlinLoggingConfiguration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.asPromise
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import notifyConnect
import serverlessSocketConnect
import serverlessSocketDisconnect
import serverlessSocketMessage

val serverScope = MainScope() + CoroutineName("Server")

@Suppress("unused")
@JsName("start")
fun start() = startDeferred.asPromise()

private val startDeferred = serverScope.async(start = CoroutineStart.LAZY) {
    buildApp {
        if (Process.getEnv("COUPLING_LOCAL_EXPRESS") == "true") installLocalWebSockets()
    }.startListening()
    Process.send("ready")
}

private fun Express.installLocalWebSockets() {
    val sockets = LocalWebSocketServer(
        WebSocketHandlers(
            connect = ::serverlessSocketConnect,
            notifyConnect = ::notifyConnect,
            message = ::serverlessSocketMessage,
            disconnect = ::serverlessSocketDisconnect,
        ),
    )
    sockets.listen()
    use { request, response, next ->
        request.asDynamic().socketCommunicator = sockets
        response.setHeader("X-Coupling-Runner", "express-local")
        next()
    }
}

fun buildApp(): Express = buildApp { }

private fun buildApp(configure: Express.() -> Unit): Express {
    val app = express()
    app.configure()
    app.middleware()
    app.routes()
    return app
}

private suspend fun Express.startListening() = CompletableDeferred<Unit>()
    .apply {
        listen(port) {
            logStartup(port, Config.BUILD_DATE, Config.GIT_REV, env)
            complete(Unit)
        }
    }.await()

fun main() {
    val logging = KotlinLoggingConfiguration.direct
    logging.formatter = JsonFormatter.withStructuredFields(logging.formatter)
    if (Process.getEnv("IS_OFFLINE") != "true" &&
        Process.getEnv("AWS_LAMBDA_FUNCTION_NAME").unsafeCast<String?>() == null
    ) {
        serverScope.launch { startDeferred.await() }
    }
}
