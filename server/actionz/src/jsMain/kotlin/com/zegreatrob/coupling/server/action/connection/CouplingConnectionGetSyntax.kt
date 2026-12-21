package com.zegreatrob.coupling.server.action.connection

import com.zegreatrob.coupling.model.CouplingConnection
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.repository.LiveInfoRepository
import com.zegreatrob.coupling.repository.secret.SecretListGet
import kotlin.time.Clock
import kotlin.time.Instant

interface CouplingConnectionGetSyntax {
    val liveInfoRepository: LiveInfoRepository
    val secretRepository: SecretListGet
    val connectionTime: Instant get() = Clock.System.now()

    suspend fun PartyId.loadConnections(): List<CouplingConnection> {
        val connections = liveInfoRepository.connectionList(this)
        if (connections.none { it.secretId != null }) return connections
        val secrets = secretRepository.getSecrets(this).map { it.data.element }
        val now = connectionTime
        val active = secrets.filter { secret -> secret.expiresAt?.let { now < it } ?: true }.map { it.id }.toSet()
        return connections.filter { it.secretId == null || it.secretId in active }
    }

    suspend fun activeConnectionsFor(connectionId: String): List<CouplingConnection>? = liveInfoRepository.get(connectionId)
        ?.partyId?.loadConnections()
        ?.takeIf { connections -> connections.any { it.connectionId == connectionId } }
}
