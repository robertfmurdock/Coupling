package com.zegreatrob.coupling.server.action.connection

import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSet
import com.zegreatrob.testmints.action.annotation.ActionMint

@ActionMint
data class ReportDocCommand(val connectionId: String, val doc: PairingSet?) {

    interface Dispatcher : CouplingConnectionGetSyntax {
        suspend fun perform(command: ReportDocCommand) = activeConnectionsFor(command.connectionId)
            ?.let { it to couplingSocketMessage(it, command.doc) }
    }
}
