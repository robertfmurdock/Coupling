package com.zegreatrob.coupling.server.action.pairassignmentdocument

import com.zegreatrob.coupling.action.VoidResult
import com.zegreatrob.coupling.action.pairassignmentdocument.SavePairAssignmentsCommand
import com.zegreatrob.coupling.model.CouplingConnection
import com.zegreatrob.coupling.model.Message
import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSet
import com.zegreatrob.coupling.model.pairassignmentdocument.PairingSetId
import com.zegreatrob.coupling.model.party.PartyElement
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.party.with
import com.zegreatrob.coupling.model.user.UserId
import com.zegreatrob.coupling.repository.LiveInfoRepository
import com.zegreatrob.coupling.repository.discord.DiscordAccessGet
import com.zegreatrob.coupling.repository.memory.MemoryPartyRepository
import com.zegreatrob.coupling.repository.memory.MemorySecretRepository
import com.zegreatrob.coupling.repository.pairassignmentdocument.PairAssignmentDocumentSave
import com.zegreatrob.coupling.repository.slack.SlackAccessGet
import com.zegreatrob.coupling.server.action.BroadcastAction
import com.zegreatrob.coupling.server.action.connection.DisconnectPartyUserCommand
import com.zegreatrob.coupling.server.action.discord.DiscordSendSpin
import com.zegreatrob.coupling.server.action.slack.SlackSendSpin
import com.zegreatrob.coupling.stubmodel.stubPartyDetails
import com.zegreatrob.coupling.stubmodel.stubPinnedCouplingPair
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.minspy.Spy
import com.zegreatrob.minspy.SpyData
import com.zegreatrob.minspy.spyFunction
import com.zegreatrob.testmints.action.ActionCannon
import com.zegreatrob.testmints.async.ScopeMint
import com.zegreatrob.testmints.async.asyncSetup
import kotools.types.collection.notEmptyListOf
import kotools.types.text.toNotBlankString
import kotlin.test.Test
import kotlin.time.Clock

class SavePairAssignmentDocumentCommandTest {
    interface SavePairAssignmentDocumentCommandTestDispatcher :
        ServerSavePairAssignmentDocumentCommandDispatcher<SavePairAssignmentDocumentCommandTestDispatcher>,
        BroadcastAction.Dispatcher<SavePairAssignmentDocumentCommandTestDispatcher>,
        DisconnectPartyUserCommand.Dispatcher

    @Test
    fun willSendToRepository() = asyncSetup(object : SavePairAssignmentDocumentCommandTestDispatcher, ScopeMint() {
        val party = stubPartyDetails()
        override val secretRepository = MemorySecretRepository()
        override val liveInfoRepository: LiveInfoRepository get() = TODO("Not yet implemented")
        override suspend fun PartyId.loadConnections(): List<CouplingConnection> = emptyList()
        override val partyRepository = MemoryPartyRepository(UserId("-".toNotBlankString().getOrThrow()), Clock.System)
        override suspend fun sendMessageAndReturnIdWhenFail(connectionId: String, message: Message): String? = null

        val pairingSet = party.id.with(
            PairingSet(
                PairingSetId.new(),
                date = Clock.System.now(),
                pairs = notEmptyListOf(stubPinnedCouplingPair()),
            ),
        )
        override val slackRepository = SlackSendSpin { _, _, _, _ -> null }
        override val slackAccessRepository = SlackAccessGet { null }
        override val discordRepository = DiscordSendSpin { _, _ -> null }
        override val discordAccessRepository = DiscordAccessGet { null }

        override val pairAssignmentDocumentRepository = SpyPairAssignmentDocumentRepository()
            .apply { whenever(pairingSet, Unit) }
        override val cannon = ActionCannon(this)
    }) {
        partyRepository.save(party)
    } exercise {
        perform(SavePairAssignmentsCommand(party.id, pairingSet.element))
    } verify { result ->
        result.assertIsEqualTo(VoidResult.Accepted)
        pairAssignmentDocumentRepository.spyReceivedValues
            .assertIsEqualTo(listOf(pairingSet))
    }
}

class SpyPairAssignmentDocumentRepository :
    PairAssignmentDocumentSave,
    Spy<PartyElement<PairingSet>, Unit> by SpyData() {
    override suspend fun save(partyPairDocument: PartyElement<PairingSet>) = spyFunction(partyPairDocument)
}
