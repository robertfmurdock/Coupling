import com.zegreatrob.coupling.repository.dynamo.external.awsgatewaymanagement.ApiGatewayManagementApiClient
import com.zegreatrob.coupling.repository.dynamo.external.awsgatewaymanagement.DeleteConnectionCommand
import com.zegreatrob.coupling.server.Process
import com.zegreatrob.coupling.server.apiGatewayManagementApiClient
import com.zegreatrob.coupling.server.buildApp
import com.zegreatrob.coupling.server.express.middleware.middleware
import com.zegreatrob.coupling.server.external.awssdk.clientlambda.InvokeCommand
import com.zegreatrob.coupling.server.external.awssdk.clientlambda.LambdaClient
import com.zegreatrob.coupling.server.external.express.Request
import com.zegreatrob.coupling.server.external.express.express
import com.zegreatrob.coupling.server.external.serverless.http.serverlessHttp
import com.zegreatrob.coupling.server.socket.connectSocket
import com.zegreatrob.coupling.server.socket.disconnectSocket
import com.zegreatrob.coupling.server.socket.dispatchSocketMessage
import com.zegreatrob.coupling.server.socket.sendInitialSocketState
import com.zegreatrob.coupling.server.socket.socketAuthentication
import com.zegreatrob.coupling.server.socket.socketDispatcher
import com.zegreatrob.minjson.at
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.await
import kotlinx.coroutines.promise
import kotlin.js.Json
import kotlin.js.Promise
import kotlin.js.json

private val app by lazy {
    buildApp()
}

@JsExport
@JsName("serverless")
fun serverless(event: dynamic, context: dynamic): dynamic {
    event.path = if (event.path.unsafeCast<String?>() == "") "/" else event.path
    return serverlessHttp(app)(event, context)
}

private val websocketApp by lazy {
    express().apply {
        middleware()
        socketAuthentication()

        all("*path") { request, response, _ ->
            val connectionId = request.connectionId
            with(
                request.scope.async {
                    if (request.isAuthenticated != true) {
                        delete(connectionId, apiGatewayManagementApiClient()).await()
                        401
                    } else {
                        handleConnect(request, connectionId, request.event)
                    }
                },
            ) {
                invokeOnCompletion { cause ->
                    if (cause != null) {
                        response.sendStatus(403)
                            .also { println("exception $cause") }
                            .also { cause.printStackTrace() }
                    } else {
                        response.sendStatus(getCompleted())
                    }
                }
            }
        }
    }
}

@JsExport
@JsName("serverlessSocketConnect")
fun serverlessSocketConnect(event: dynamic, context: dynamic) = serverlessHttp(
    websocketApp,
    json(
        "request" to { request: dynamic, e: dynamic ->
            request.connectionId = e.requestContext.connectionId
            request.domainName = e.requestContext.domainName
            request.event = e
        },
    ),
)(event, context)

private suspend fun handleConnect(request: Request, connectionId: String, event: Any?): Int {
    if (!connectSocket(request, connectionId)) return 403
    notifyConnectLambda(event).await()
    return 200
}

private fun notifyConnectLambda(event: dynamic): Promise<Unit> {
    val options = notifyLambdaOptions()
    val client = LambdaClient(options)
    val commandOptions = json(
        "FunctionName" to "coupling-server-${Process.getEnv("STAGE")}-notifyConnect",
        "InvocationType" to "Event",
        "Payload" to JSON.stringify(event),
    )
    return client.send<Unit>(InvokeCommand(commandOptions)).catch {
        console.log("lambda invoke fail", it)
    }
}

private fun notifyLambdaOptions() = if (Process.getEnv("IS_OFFLINE") == "true") {
    json(
        "endpoint" to Process.getEnv("LAMBDA_ENDPOINT"),
        "region" to "us-east-1",
        "credentials" to json(
            "accessKeyId" to "lol",
            "secretAccessKey" to "lol",
        ),
    )
} else {
    json()
}

@JsExport
@JsName("serverlessSocketMessage")
fun serverlessSocketMessage(event: Json): dynamic {
    val connectionId = event.at<String>("/requestContext/connectionId") ?: ""
    return MainScope().promise {
        socketDispatcher().dispatchSocketMessage(connectionId, event.at<String>("body"))
        json("statusCode" to 200)
    }
}

@JsExport
@JsName("notifyConnect")
fun notifyConnect(event: Json) = MainScope().promise {
    val connectionId = event.at<String>("/requestContext/connectionId") ?: ""
    check(socketDispatcher().sendInitialSocketState(connectionId) == null)
}.then {
    json("statusCode" to 200)
}.catch {
    console.log("Notify error", it)
    json("statusCode" to 500)
}

@JsExport
@JsName("serverlessSocketDisconnect")
fun serverlessSocketDisconnect(event: dynamic) = MainScope().promise {
    val connectionId = "${event.requestContext.connectionId}"
    socketDispatcher().disconnectSocket(connectionId)
    json("statusCode" to 200)
}

private fun delete(connectionId: String, managementApi: ApiGatewayManagementApiClient) = managementApi.send(
    DeleteConnectionCommand(json("ConnectionId" to connectionId)),
)
