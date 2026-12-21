package com.zegreatrob.coupling.server.action.connection

import com.zegreatrob.testmints.action.annotation.ActionMint

@ActionMint
data class ConnectionsQuery(val connectionId: String) {

    interface Dispatcher : CouplingConnectionGetSyntax {
        suspend fun perform(command: ConnectionsQuery) = activeConnectionsFor(command.connectionId)
            ?.let { it to couplingSocketMessage(it, null) }
    }
}
