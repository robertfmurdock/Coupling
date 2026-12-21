package com.zegreatrob.coupling.sdk

import com.apollographql.apollo.api.Optional
import com.zegreatrob.coupling.action.secret.CreateSecretCommand
import com.zegreatrob.coupling.model.party.Secret
import com.zegreatrob.coupling.sdk.gql.GqlTrait
import com.zegreatrob.coupling.sdk.schema.CreateSecretMutation
import com.zegreatrob.coupling.sdk.schema.type.CreateSecretInput

interface SdkCreateSecretCommandDispatcher :
    CreateSecretCommand.Dispatcher,
    GqlTrait {

    override suspend fun perform(command: CreateSecretCommand) = CreateSecretMutation(createSecretInput(command)).execute()
        .data
        ?.createSecret
        ?.toDomain()

    private fun createSecretInput(command: CreateSecretCommand) = CreateSecretInput(
        partyId = command.partyId,
        description = command.description,
        readOnly = Optional.present(command.readOnly),
        expiresAt = Optional.presentIfNotNull(command.expiresAt),
    )
}

internal fun CreateSecretMutation.CreateSecret.toDomain(): Pair<Secret, String> = Secret(
    id = secretId,
    readOnly = readOnly,
    description = description,
    createdTimestamp = createdTimestamp,
    lastUsedTimestamp = lastUsedTimestamp,
    expiresAt = expiresAt,
) to secretToken
