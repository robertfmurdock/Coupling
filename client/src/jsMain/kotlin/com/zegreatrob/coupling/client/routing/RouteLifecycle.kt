package com.zegreatrob.coupling.client.routing

import com.zegreatrob.coupling.logging.StructuredLogFields
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CancellationException
import kotlin.time.TimeSource
import kotlin.uuid.Uuid

internal class RouteLifecycle(private val routeTemplate: String) {
    val navigationId = Uuid.random()
    private val startedAt = TimeSource.Monotonic.markNow()
    private var terminal = false

    fun ready(actionUsable: Boolean) = record(if (actionUsable) "success" else "error", actionUsable)

    fun queryUnavailable(failure: Throwable?) = record(
        outcome = if (failure is CancellationException) "cancelled" else "error",
        actionUsable = false,
    )

    private fun record(outcome: String, actionUsable: Boolean) {
        if (terminal) return
        terminal = true
        val fields = mapOf(
            "route_event" to "route-lifecycle",
            "route_template" to routeTemplate,
            "route_navigation_id" to navigationId,
            "route_outcome" to outcome,
            "route_duration_ms" to startedAt.elapsedNow().inWholeMicroseconds.toDouble() / 1000.0,
            "route_action_usable" to actionUsable,
            "command_trace_id" to navigationId,
        )
        val payload = StructuredLogFields(fields)
        KotlinLogging.logger("ActionLogger").atInfo {
            this.payload = payload
            message = payload.toString()
        }
    }
}

internal suspend fun <R> runRouteQuery(
    onUnavailable: ((Throwable?) -> Unit)?,
    query: suspend () -> R?,
): R? = try {
    query().also { if (it == null) onUnavailable?.invoke(null) }
} catch (failure: Throwable) {
    onUnavailable?.invoke(failure)
    throw failure
}
