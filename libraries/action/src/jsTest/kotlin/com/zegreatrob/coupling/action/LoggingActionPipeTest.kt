package com.zegreatrob.coupling.action

import com.zegreatrob.coupling.logging.JsonFormatter
import com.zegreatrob.coupling.logging.Message
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.action.async.SuspendAction
import com.zegreatrob.testmints.async.asyncSetup
import io.github.oshai.kotlinlogging.Appender
import io.github.oshai.kotlinlogging.KLoggingEvent
import io.github.oshai.kotlinlogging.KotlinLoggingConfiguration
import io.github.oshai.kotlinlogging.Level
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.uuid.Uuid

class LoggingActionPipeTest {
    @Test
    fun completedActionsExposeTypedFieldsAndKeepTheirFormattedMessage() = asyncSetup(object {
        val events = mutableListOf<KLoggingEvent>()
        val originalAppender = KotlinLoggingConfiguration.direct.appender
        val pipe = LoggingActionPipe(Uuid.random())
    }) {
        KotlinLoggingConfiguration.direct.appender = object : Appender {
            override fun log(loggingEvent: KLoggingEvent) {
                events.add(loggingEvent)
            }
        }
    } exercise {
        try {
            pipe.execute(Unit, SuccessfulAction)
        } finally {
            KotlinLoggingConfiguration.direct.appender = originalAppender
        }
        events.toList()
    } verify { capturedEvents ->
        val start = capturedEvents.first { it.payload?.get("command_phase") == "start" }
        val end = capturedEvents.first { it.payload?.get("command_phase") == "end" }
        (start.message == start.payload.toString()).assertIsEqualTo(true)
        (end.message == end.payload.toString()).assertIsEqualTo(true)
        (end.payload?.get("command_duration_ms") is Number).assertIsEqualTo(true)
        (end.payload?.get("command_trace_id") == start.payload?.get("command_trace_id")).assertIsEqualTo(true)
        val formatter = JsonFormatter.withStructuredFields(JsonFormatter)
        val formatted = formatter.formatMessage(end)
        val formattedEvent = Json.decodeFromString<Message>(formatted)
        formattedEvent.message.assertIsEqualTo(end.message)
        formattedEvent.properties.assertIsEqualTo(null)
        val command = requireNotNull(formattedEvent.structuredProperties)
        command["command_trace_id"].assertIsEqualTo(JsonPrimitive(pipe.traceId.toString()))
        command["command_phase"].assertIsEqualTo(JsonPrimitive("end"))
        command.keys.assertIsEqualTo(setOf("command_action", "command_phase", "command_trace_id", "command_duration_ms"))
        val duration = command["command_duration_ms"]?.jsonPrimitive
        duration?.isString.assertIsEqualTo(false)
        duration?.content?.toDoubleOrNull().assertIsEqualTo(end.payload?.get("command_duration_ms"))
        val renamed = Json.decodeFromString<Message>(formatter.formatMessage(end.copy(loggerName = "OtherLogger")))
        renamed.structuredProperties.assertIsEqualTo(command)
        Json.decodeFromString<Message>(JsonFormatter.formatMessage(end)).structuredProperties.assertIsEqualTo(null)
    }

    @Test
    fun cancellationPropagatesWithoutLoggingAnError() = asyncSetup(object {
        val failure = CancellationException("request cancelled")
        val events = mutableListOf<KLoggingEvent>()
        val originalAppender = KotlinLoggingConfiguration.direct.appender
        val pipe = LoggingActionPipe(Uuid.random())
    }) {
        KotlinLoggingConfiguration.direct.appender = object : Appender {
            override fun log(loggingEvent: KLoggingEvent) {
                events.add(loggingEvent)
            }
        }
    } exercise {
        try {
            runCatching { pipe.execute(Unit, ThrowingAction(failure)) }
        } finally {
            KotlinLoggingConfiguration.direct.appender = originalAppender
        }
    } verify { result ->
        result.exceptionOrNull().assertIsEqualTo(failure)
        events.filter { it.level == Level.ERROR }.assertIsEqualTo(emptyList())
        events.filter { it.message?.contains("command_phase=end") == true }
            .map { it.message?.contains("command_cancelled=true") }
            .assertIsEqualTo(listOf(true))
        events.any { it.message?.contains("command_error=true") == true }.assertIsEqualTo(false)
        val end = events.single { it.payload?.get("command_phase") == "end" }
        val formatted = JsonFormatter.withStructuredFields(JsonFormatter).formatMessage(end)
        val command = Json.decodeFromString<Message>(formatted).structuredProperties
        command?.get("command_cancelled").assertIsEqualTo(JsonPrimitive(true))
        command?.get("command_error").assertIsEqualTo(JsonPrimitive(false))
    }

    @Test
    fun ordinaryFailureIsLoggedAndPropagates() = asyncSetup(object {
        val failure = IllegalStateException("request failed")
        val events = mutableListOf<KLoggingEvent>()
        val originalAppender = KotlinLoggingConfiguration.direct.appender
        val pipe = LoggingActionPipe(Uuid.random())
    }) {
        KotlinLoggingConfiguration.direct.appender = object : Appender {
            override fun log(loggingEvent: KLoggingEvent) {
                events.add(loggingEvent)
            }
        }
    } exercise {
        try {
            runCatching { pipe.execute(Unit, ThrowingAction(failure)) }
        } finally {
            KotlinLoggingConfiguration.direct.appender = originalAppender
        }
    } verify { result ->
        result.exceptionOrNull().assertIsEqualTo(failure)
        events.filter { it.level == Level.ERROR }.map { it.cause }.assertIsEqualTo(listOf(failure))
    }
}

private class ThrowingAction(private val failure: Throwable) : SuspendAction<Unit, Unit> {
    override suspend fun execute(dispatcher: Unit): Unit = throw failure
}

private data object SuccessfulAction : SuspendAction<Unit, Unit> {
    override suspend fun execute(dispatcher: Unit) = Unit
}
