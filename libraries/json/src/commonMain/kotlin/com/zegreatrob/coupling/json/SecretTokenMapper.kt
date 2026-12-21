package com.zegreatrob.coupling.json

import com.zegreatrob.coupling.model.party.Secret

fun Pair<Secret, String>.toModel() = GqlSecretToken(
    secretId = first.id,
    readOnly = first.readOnly,
    description = first.description,
    createdTimestamp = first.createdTimestamp,
    lastUsedTimestamp = first.lastUsedTimestamp,
    expiresAt = first.expiresAt,
    secretToken = second,
)
