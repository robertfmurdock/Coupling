package com.zegreatrob.coupling.logging

import io.github.oshai.kotlinlogging.Formatter
import io.github.oshai.kotlinlogging.KLoggingEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.time.Clock
import kotlin.uuid.Uuid

data object JsonFormatter : Formatter {

    override fun formatMessage(loggingEvent: KLoggingEvent): String = loggingEvent.formatMessage()

    fun withStructuredFields(fallback: Formatter): Formatter = object : Formatter {
        override fun formatMessage(loggingEvent: KLoggingEvent): String = if (loggingEvent.payload is StructuredLogFields) {
            loggingEvent.formatMessage(includeStructuredFields = true)
        } else {
            fallback.formatMessage(loggingEvent)
        }
    }

    private fun KLoggingEvent.formatMessage(includeStructuredFields: Boolean = false) = Json.encodeToString(
        Message.serializer(),
        Message(
            level = level.name,
            name = loggerName,
            message = message,
            properties = payload
                ?.takeUnless { it is StructuredLogFields }
                ?.mapValues { (_, value) -> value.toString() },
            timestamp = Clock.System.now().toString(),
            marker = marker?.getName(),
            stackTrace = cause.throwableToString(),
            structuredProperties = (payload as? StructuredLogFields)
                ?.takeIf { includeStructuredFields }
                ?.let(::structuredProperties),
        ),
    )

    private fun structuredProperties(payload: StructuredLogFields) = buildJsonObject {
        payload.fields.forEach { (name, value) ->
            val property = when (value) {
                is String -> JsonPrimitive(value)
                is Number -> JsonPrimitive(value)
                is Boolean -> JsonPrimitive(value)
                is Uuid -> JsonPrimitive(value.toString())
                else -> null
            }
            property?.let { put(name, it) }
        }
    }

    private fun Throwable?.throwableToString(): List<String> {
        if (this == null) {
            return emptyList()
        }
        var msg = emptyList<String>()
        var current = this
        while (current != null && current.cause != current) {
            msg = msg + ", Caused by: '${current.message}'"
            current = current.cause
        }
        return msg
    }
}
