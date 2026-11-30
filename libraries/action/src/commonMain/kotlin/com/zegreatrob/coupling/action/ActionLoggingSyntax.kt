package com.zegreatrob.coupling.action

import com.zegreatrob.coupling.logging.StructuredLogFields
import com.zegreatrob.testmints.action.Action
import com.zegreatrob.testmints.action.ActionWrapper
import kotlinx.coroutines.CancellationException
import kotlin.time.Duration
import kotlin.time.TimeSource
import kotlin.uuid.Uuid

interface ActionLoggingSyntax :
    LoggingProvider,
    TraceIdProvider {

    fun <I : Action, O> log(action: I, block: (I) -> O) = action.logBlock { block(action) }

    suspend fun <I : Action, O> logAsync(action: I, block: suspend (I) -> O) = action.logBlock { block(action) }

    private inline fun <I : Action, O> I.logBlock(anotherBlock: () -> O): O {
        val actionName = if (this is ActionWrapper<*, *>) action::class.simpleName else this::class.simpleName
        val invocationId = Uuid.random()
        logStart(actionName, invocationId)
        val started = TimeSource.Monotonic.markNow()

        val result = try {
            anotherBlock()
        } catch (failure: Throwable) {
            logFailure(failure, actionName, invocationId, started.elapsedNow())
            throw failure
        }
        logEnd(actionName, invocationId, started.elapsedNow())
        return result
    }

    private fun commandFields(className: String?, invocationId: Uuid, phase: String) = mapOf(
        "command_action" to className,
        "command_phase" to phase,
        "command_trace_id" to traceId,
        "command_invocation_id" to invocationId,
    )

    private fun logStart(className: String?, invocationId: Uuid) = logger.atInfo {
        payload = commandFields(className, invocationId, "start").withLegacyFields(
            "action" to className,
            "type" to "Start",
            "traceId" to traceId,
        )
        message = payload.toString()
    }

    private fun logEnd(className: String?, invocationId: Uuid, duration: Duration) = logger.atInfo {
        payload = terminalFields(className, invocationId, duration, "success").withLegacyFields(
            "action" to className,
            "type" to "End",
            "duration" to "$duration",
            "traceId" to traceId,
        )
        message = payload.toString()
    }

    private fun logFailure(failure: Throwable, className: String?, invocationId: Uuid, duration: Duration) = logger.atInfo {
        val cancelled = failure is CancellationException
        val outcome = if (cancelled) "cancelled" else "error"
        val fields = terminalFields(className, invocationId, duration, outcome) + mapOf(
            "command_error" to !cancelled,
            "command_cancelled" to cancelled,
        )
        payload = fields.withLegacyFields(
            "action" to className,
            "type" to "End",
            "traceId" to traceId,
        )
        message = payload.toString()
        cause = failure
    }

    private fun terminalFields(
        className: String?,
        invocationId: Uuid,
        duration: Duration,
        outcome: String,
    ) = commandFields(className, invocationId, "end") + mapOf(
        "command_duration_ms" to duration.inWholeMicroseconds.toDouble() / 1000.0,
        "command_outcome" to outcome,
    )

    private fun Map<String, Any?>.withLegacyFields(vararg fields: Pair<String, Any?>) = StructuredLogFields(
        fields = this,
        legacyPayload = this + fields,
    )
}
