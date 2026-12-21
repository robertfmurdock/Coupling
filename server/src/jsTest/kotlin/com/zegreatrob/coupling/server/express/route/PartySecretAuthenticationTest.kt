package com.zegreatrob.coupling.server.express.route

import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.party.Secret
import com.zegreatrob.coupling.model.party.SecretId
import com.zegreatrob.coupling.model.party.with
import com.zegreatrob.coupling.server.express.Config
import com.zegreatrob.coupling.server.external.express.Next
import com.zegreatrob.coupling.server.external.express.Request
import com.zegreatrob.coupling.server.external.express.Response
import com.zegreatrob.coupling.server.secret.JwtSecretHandler
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import kotlinx.coroutines.CompletableDeferred
import kotlin.js.json
import kotlin.test.Test
import kotlin.time.Instant
import kotlin.uuid.Uuid

class PartySecretAuthenticationTest {
    @Test
    fun expressRejectsPartyTokenFromTheDeadlineOnward() = asyncSetup(object {
        val deadline = Instant.parse("2040-01-01T00:00:00Z")
        val secret = Secret(SecretId.new(), "temporary", Instant.fromEpochSeconds(1), null, expiresAt = deadline)
        lateinit var token: String
    }) {
        token = testIssuer().createSecret(PartyId(Uuid.random().toString()).with(secret))
    } exercise {
        listOf(-1, 0, 1).map { authenticate(token, deadline.toEpochMilliseconds() + it) }
    } verify { outcomes ->
        outcomes.assertIsEqualTo(listOf("accepted", "TokenExpiredError", "TokenExpiredError"))
    }

    private fun testIssuer(): JwtSecretHandler {
        val process = js("process")
        val original = process.env
        try {
            process.env = json("DISCORD_MODE" to "simulated", "SECRET_SIGNING_SECRET" to Uuid.random().toString())
            return object : JwtSecretHandler {
                override val secretIssuer = Config.publicUrl
                override val secretAudience = "${Config.publicUrl}/api"
                override val secretSigningSecret = Config.secretSigningSecret
            }
        } finally {
            process.env = original
        }
    }

    private suspend fun authenticate(token: String, millis: Long): String {
        val date = js("Date")
        val original = date.now
        val request = json("headers" to json("authorization" to "Bearer $token"), "method" to "GET").unsafeCast<Request>()
        val outcome = CompletableDeferred<String>()
        val next = { error: dynamic ->
            outcome.complete(error?.inner?.name as String? ?: if (request.auth != null) "accepted" else "missing")
        }
        try {
            date.now = { millis.toDouble() }
            jwtMiddleware(allowReadOnly = true)(request, json().unsafeCast<Response>(), next.unsafeCast<Next>())
            return outcome.await()
        } finally {
            date.now = original
        }
    }
}
