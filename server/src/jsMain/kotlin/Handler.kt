import com.zegreatrob.coupling.repository.dynamo.external.awsgatewaymanagement.ApiGatewayManagementApiClient
import com.zegreatrob.coupling.repository.dynamo.external.awsgatewaymanagement.DeleteConnectionCommand
import com.zegreatrob.coupling.server.Process
import com.zegreatrob.coupling.server.apiGatewayManagementApiClient
import com.zegreatrob.coupling.server.buildApp
import com.zegreatrob.coupling.server.external.awssdk.clientlambda.InvokeCommand
import com.zegreatrob.coupling.server.external.awssdk.clientlambda.LambdaClient
import com.zegreatrob.coupling.server.external.serverless.http.ServerlessResponse
import com.zegreatrob.coupling.server.external.serverless.http.serverlessHttp
import com.zegreatrob.coupling.server.socket.SocketApplication
import com.zegreatrob.coupling.server.socket.SocketConnectResult
import com.zegreatrob.coupling.server.socket.socketConnectApp
import com.zegreatrob.minjson.at
import kotlinx.coroutines.await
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

private val sockets = SocketApplication()

private val websocketApp by lazy {
    socketConnectApp { request, result ->
        when (result) {
            SocketConnectResult.Unauthenticated -> delete(request.connectionId, apiGatewayManagementApiClient()).await()
            SocketConnectResult.Forbidden -> Unit
            SocketConnectResult.Connected -> notifyConnectLambda(request.event).await()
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
            request.event = e
        },
    ),
)(event, context)

private fun notifyConnectLambda(event: dynamic): Promise<Unit> {
    val client = LambdaClient(json())
    val commandOptions = json(
        "FunctionName" to "coupling-server-${Process.getEnv("STAGE")}-notifyConnect",
        "InvocationType" to "Event",
        "Payload" to JSON.stringify(event),
    )
    return client.send<Unit>(InvokeCommand(commandOptions)).catch {
        console.log("lambda invoke fail", it)
    }
}

@JsExport
@JsName("serverlessSocketMessage")
fun serverlessSocketMessage(event: Json): Promise<ServerlessResponse> {
    val connectionId = event.at<String>("/requestContext/connectionId") ?: ""
    return sockets.message(connectionId, event.at<String>("body")).then {
        ServerlessResponse(statusCode = 200)
    }
}

@JsExport
@JsName("notifyConnect")
fun notifyConnect(event: Json) = sockets.notifyConnect(event.at<String>("/requestContext/connectionId") ?: "").then {
    ServerlessResponse(statusCode = 200)
}.catch {
    console.log("Notify error", it)
    ServerlessResponse(statusCode = 500)
}

@JsExport
@JsName("serverlessSocketDisconnect")
fun serverlessSocketDisconnect(event: dynamic) = sockets.disconnect("${event.requestContext.connectionId}").then {
    ServerlessResponse(statusCode = 200)
}

private fun delete(connectionId: String, managementApi: ApiGatewayManagementApiClient) = managementApi.send(
    DeleteConnectionCommand(json("ConnectionId" to connectionId)),
)
