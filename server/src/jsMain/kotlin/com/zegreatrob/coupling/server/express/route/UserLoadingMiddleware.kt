package com.zegreatrob.coupling.server.express.route

import com.zegreatrob.coupling.action.LoggingActionPipe
import com.zegreatrob.coupling.action.valueOrNull
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.party.SecretId
import com.zegreatrob.coupling.model.party.SecretUsed
import com.zegreatrob.coupling.model.user.UserDetails
import com.zegreatrob.coupling.model.user.UserId
import com.zegreatrob.coupling.server.UserDataService
import com.zegreatrob.coupling.server.action.user.FindOrCreateUserAction
import com.zegreatrob.coupling.server.express.async
import com.zegreatrob.coupling.server.external.express.Handler
import com.zegreatrob.coupling.server.external.express.Request
import com.zegreatrob.coupling.server.secretRepository
import com.zegreatrob.testmints.action.ActionCannon
import kotools.types.text.toNotBlankString
import kotlin.time.Clock
import kotlin.uuid.Uuid

fun userLoadingMiddleware(): Handler = { request, _, next ->
    val auth = request.auth
    if (auth == null) {
        request.setUser(null)
        next()
    } else {
        request.scope.async({ _, _ -> next() }) {
            val userEmail = auth["https://zegreatrob.com/email"].asDynamic()
            val secretId = SecretId("${auth["https://zegreatrob.com/secret-id"]}")
            if (userEmail == null && secretId != null) {
                userFromSecret(
                    partyId = PartyId("${auth["sub"]}"),
                    secretId = secretId,
                    readOnly = request.isReadOnlySecret,
                )
            } else {
                authCannon(userEmail, request.traceId)
                    .fire(FindOrCreateUserAction)
                    .valueOrNull()
            }
                .let(request::setUser)
        }
    }
}

private suspend fun userFromSecret(partyId: PartyId, secretId: SecretId, readOnly: Boolean): UserDetails? {
    val secretUserId = secretId.value
    val secretRepository = secretRepository(UserId(secretUserId))
    return if (!secretRepository.save(SecretUsed(partyId, secretId, Clock.System.now()))) {
        null
    } else {
        UserDetails(
            id = UserId(secretUserId),
            email = secretUserId,
            connectedEmails = emptySet(),
            authorizedPartyIds = setOf(partyId),
            stripeCustomerId = null,
            connectSecretId = null,
            isReadOnlySecret = readOnly,
        )
    }
}

private suspend fun authCannon(userEmail: Any?, traceId: Uuid) = ActionCannon(
    UserDataService.authActionDispatcher(UserId("$userEmail".toNotBlankString().getOrThrow()), traceId),
    LoggingActionPipe(traceId),
)

fun Request.setUser(user: UserDetails?) {
    with(asDynamic()) {
        this.user = user
        this.isAuthenticated = user != null
    }
}
