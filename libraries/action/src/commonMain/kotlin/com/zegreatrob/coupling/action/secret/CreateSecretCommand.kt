package com.zegreatrob.coupling.action.secret

import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.party.Secret
import com.zegreatrob.testmints.action.annotation.ActionMint
import kotlin.time.Instant

@ActionMint
data class CreateSecretCommand(
    val partyId: PartyId,
    val description: String,
    val readOnly: Boolean = false,
    val expiresAt: Instant? = null,
) {
    fun interface Dispatcher {
        suspend fun perform(command: CreateSecretCommand): Pair<Secret, String>?
    }
}
