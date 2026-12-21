package com.zegreatrob.coupling.server.action

import com.zegreatrob.coupling.model.CouplingConnection
import com.zegreatrob.coupling.model.party.with
import com.zegreatrob.coupling.repository.memory.MemoryLiveInfoRepository
import com.zegreatrob.coupling.repository.memory.MemorySecretRepository
import com.zegreatrob.coupling.server.action.connection.ConnectionsQuery
import com.zegreatrob.coupling.server.action.connection.ReportDocCommand
import com.zegreatrob.coupling.stubmodel.stubPartyId
import com.zegreatrob.coupling.stubmodel.stubPlayer
import com.zegreatrob.coupling.stubmodel.stubSecret
import com.zegreatrob.coupling.stubmodel.uuidString
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class SecretConnectionTest {
    @Test
    fun deadlineStopsBroadcastsInitialStateAndIncomingUpdates() = asyncSetup(object : ConnectionsQuery.Dispatcher, ReportDocCommand.Dispatcher {
        override val liveInfoRepository = MemoryLiveInfoRepository()
        override val secretRepository = MemorySecretRepository()
        val party = stubPartyId()
        val deadline = Instant.parse("2040-01-01T00:00:00Z")
        override var connectionTime = deadline - 1.milliseconds
        val secret = stubSecret().copy(expiresAt = deadline)
        val temporary = CouplingConnection(uuidString(), party, stubPlayer(), secret.id)
        val ordinary = CouplingConnection(uuidString(), party, stubPlayer())
    }) {
        secretRepository.save(party.with(secret))
        liveInfoRepository.save(temporary)
        liveInfoRepository.save(ordinary)
    } exercise {
        val before = perform(ConnectionsQuery(temporary.connectionId))
        connectionTime = deadline
        val recipients = party.loadConnections()
        val initial = perform(ConnectionsQuery(temporary.connectionId))
        val update = perform(ReportDocCommand(temporary.connectionId, null))
        listOf(before?.first?.toSet(), recipients.toSet(), initial?.first?.toSet(), update?.first?.toSet())
    } verifyAnd { results ->
        results.assertIsEqualTo(listOf(setOf(ordinary, temporary), setOf(ordinary), null, null))
    } teardown {
        liveInfoRepository.deleteIt(party, temporary.connectionId)
        liveInfoRepository.deleteIt(party, ordinary.connectionId)
    }
}
