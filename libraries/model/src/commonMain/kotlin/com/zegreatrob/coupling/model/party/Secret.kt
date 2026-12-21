package com.zegreatrob.coupling.model.party

import kotlin.time.Instant

data class Secret(
    val id: SecretId,
    val description: String,
    val createdTimestamp: Instant,
    val lastUsedTimestamp: Instant?,
    val readOnly: Boolean = false,
    val expiresAt: Instant? = null,
)

data class SecretUsed(val partyId: PartyId, val secretId: SecretId, val lastUsedTimestamp: Instant)
