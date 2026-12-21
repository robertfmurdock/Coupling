package com.zegreatrob.coupling.json

import com.zegreatrob.coupling.model.PartyRecord
import com.zegreatrob.coupling.model.party.Secret
import com.zegreatrob.coupling.model.party.with

fun GqlPartySecret.toModel(): PartyRecord<Secret> = PartyRecord(
    partyId.with(
        Secret(
            id = id,
            readOnly = readOnly,
            createdTimestamp = createdTimestamp,
            description = description,
            lastUsedTimestamp = lastUsedTimestamp,
            expiresAt = expiresAt,
        ),
    ),
    modifyingUserId = modifyingUserEmail,
    isDeleted = isDeleted,
    timestamp = timestamp,
)

fun PartyRecord<Secret>.toSerializable() = GqlPartySecret(
    id = data.element.id,
    readOnly = data.element.readOnly,
    createdTimestamp = data.element.createdTimestamp,
    lastUsedTimestamp = data.element.lastUsedTimestamp,
    expiresAt = data.element.expiresAt,
    description = data.element.description,
    partyId = data.partyId,
    modifyingUserEmail = modifyingUserId,
    isDeleted = isDeleted,
    timestamp = timestamp,
)
