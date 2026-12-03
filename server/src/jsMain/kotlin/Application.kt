import com.zegreatrob.coupling.json.toJsonString
import com.zegreatrob.coupling.json.toSerializable
import com.zegreatrob.coupling.model.Message
import com.zegreatrob.coupling.server.action.SocketCommunicator
import com.zegreatrob.coupling.server.buildApp
import com.zegreatrob.coupling.server.external.express.Express
import com.zegreatrob.coupling.server.socket.SocketApplication
import com.zegreatrob.coupling.server.socket.socketConnectApp
import kotlinx.js.JsPlainObject
import kotlin.js.Promise

@JsPlainObject
external interface Application {
    val http: Express
    val connect: Express
    val message: (String, String?) -> Promise<Unit>
    val notifyConnect: (String) -> Promise<Unit>
    val disconnect: (String) -> Promise<Unit>
}

@JsExport
@JsName("createApplication")
fun createApplication(deliver: (String, String) -> Boolean): Application {
    val communicator = object : SocketCommunicator {
        override suspend fun sendMessageAndReturnIdWhenFail(
            connectionId: String,
            message: Message,
        ): String? = connectionId.takeUnless { deliver(it, message.toSerializable().toJsonString()) }
    }
    val sockets = SocketApplication(communicator)
    return Application(
        http = buildApp(communicator),
        connect = socketConnectApp(communicator),
        message = sockets::message,
        notifyConnect = sockets::notifyConnect,
        disconnect = sockets::disconnect,
    )
}
