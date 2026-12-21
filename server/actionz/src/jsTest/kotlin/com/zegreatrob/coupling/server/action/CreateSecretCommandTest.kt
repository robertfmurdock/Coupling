package com.zegreatrob.coupling.server.action

import com.zegreatrob.coupling.action.secret.CreateSecretCommand
import com.zegreatrob.coupling.model.elements
import com.zegreatrob.coupling.model.party.PartyElement
import com.zegreatrob.coupling.model.party.Secret
import com.zegreatrob.coupling.model.party.with
import com.zegreatrob.coupling.repository.memory.MemorySecretRepository
import com.zegreatrob.coupling.stubmodel.stubPartyId
import com.zegreatrob.coupling.stubmodel.uuidString
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.minspy.SpyData
import com.zegreatrob.minspy.spyFunction
import com.zegreatrob.testmints.async.asyncSetup
import kotlin.test.Test
import kotlin.time.Instant

class CreateSecretCommandTest {

    @Test
    fun rejectsElapsedDeadlineBeforeSavingOrSigning() = asyncSetup(object : ServerCreateSecretCommandDispatcher {
        override val secretRepository = MemorySecretRepository()
        override val secretGenerator = PartySecretGenerator { error("Must not issue a token") }
        val partyId = stubPartyId()
    }) exercise {
        perform(CreateSecretCommand(partyId, "elapsed", expiresAt = Instant.fromEpochSeconds(1)))
    } verify { result ->
        result.assertIsEqualTo(null)
        secretRepository.getSecrets(partyId).elements.assertIsEqualTo(emptyList())
    }

    @Test
    fun willSaveAndGenerateSecret() = asyncSetup(object : ServerCreateSecretCommandDispatcher {
        override val secretRepository = MemorySecretRepository()
        val expectedSecretToken = uuidString()
        val spy = SpyData<PartyElement<Secret>, String>().apply {
            spyWillReturn(expectedSecretToken)
        }
        override val secretGenerator = PartySecretGenerator(spy::spyFunction)
        val partyId = stubPartyId()
        val description = uuidString()
    }) exercise {
        perform(CreateSecretCommand(partyId, description, readOnly = true))
    } verify { result ->
        val (secret, token) = result!!
        token.assertIsEqualTo(expectedSecretToken)
        secret.description.assertIsEqualTo(description)
        secret.readOnly.assertIsEqualTo(true)
        secretRepository.getSecrets(partyId).elements
            .assertIsEqualTo(listOf(secret))
        spy.spyReceivedValues
            .assertIsEqualTo(listOf(partyId.with(secret)))
    }
}
