package com.zegreatrob.coupling.server.action

import com.zegreatrob.coupling.action.secret.CreateSecretCommand
import com.zegreatrob.coupling.model.party.PartyElement
import com.zegreatrob.coupling.model.party.Secret
import com.zegreatrob.coupling.model.party.SecretId
import com.zegreatrob.coupling.model.party.with
import com.zegreatrob.coupling.repository.secret.SecretSave
import kotlin.time.Clock
import kotlin.time.Instant

interface ServerCreateSecretCommandDispatcher : CreateSecretCommand.Dispatcher {
    val secretRepository: SecretSave
    val secretGenerator: PartySecretGenerator

    override suspend fun perform(command: CreateSecretCommand): Pair<Secret, String>? = command.partySecret()
        ?.save()
        ?.oneTimeSecretValueGeneration()

    private suspend fun PartyElement<Secret>.oneTimeSecretValueGeneration() = Pair(
        first = element,
        second = secretGenerator.createSecret(this),
    )

    private suspend fun PartyElement<Secret>.save() = apply { secretRepository.save(this) }

    private fun CreateSecretCommand.partySecret(): PartyElement<Secret>? {
        val now = Clock.System.now()
        val deadline = expiresAt?.let { Instant.fromEpochSeconds(it.epochSeconds) }
        if (deadline != null && deadline <= now) return null
        return partyId.with(
            Secret(
                id = SecretId.new(),
                description = description,
                readOnly = readOnly,
                createdTimestamp = now,
                lastUsedTimestamp = null,
                expiresAt = deadline,
            ),
        )
    }
}
