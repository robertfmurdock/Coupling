package com.zegreatrob.coupling.cli

import com.github.ajalt.clikt.command.SuspendingCliktCommand
import com.github.ajalt.clikt.core.context
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.versionOption
import com.zegreatrob.coupling.auth0.management.KtorAuth0Client
import com.zegreatrob.coupling.cli.party.Party
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class CouplingCli(private val readAccessToken: suspend () -> String?) : SuspendingCliktCommand() {

    init {
        versionOption(couplingVersion())
        context { readEnvvar = { key -> getEnv(key) } }
    }

    private val env by option().default("production")

    override suspend fun run() {
        val accessToken = readAccessToken()
        if (accessToken == null) {
            if (currentContext.invokedSubcommand is Party) return
            echo("You are not currently logged in. Some functions will not work.")
            echo("Run `coupling login` to log in.")
        } else {
            accessToken.expiration()
                ?.let { considerRefreshingToken(it) }
        }
    }

    private suspend fun considerRefreshingToken(expiration: Instant) {
        val tokens = loadTokens()
        val refreshToken = tokens?.refreshToken()
        val env = tokens?.env()
        val environment = Auth0Environment.map[env]
        if (env != null && environment != null && refreshToken != null &&
            expiration < Clock.System.now().plus(15.minutes)
        ) {
            refreshAccessToken(refreshToken, environment, env)
        }
    }

    private fun String.expiration(): Instant? = decodeJwt(this)["exp"]
        ?.toLong()
        ?.let { Instant.fromEpochSeconds(it) }

    private suspend fun refreshAccessToken(
        refreshToken: String,
        environment: Auth0Environment,
        env: String,
    ) {
        val client = KtorAuth0Client()
        val result = client.refreshAccess(refreshToken, environment.audience, environment.clientId)
        if (result.error == null) {
            saveTokens(result, env)
        } else {
            echo(result.error, err = true)
        }
    }
}

expect fun decodeJwt(accessToken: String): Map<String, String>
