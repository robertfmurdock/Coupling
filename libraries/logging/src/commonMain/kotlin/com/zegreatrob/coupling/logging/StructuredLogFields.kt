package com.zegreatrob.coupling.logging

class StructuredLogFields(
    val fields: Map<String, Any?>,
    private val legacyPayload: Map<String, Any?> = fields,
) : Map<String, Any?> by legacyPayload {
    override fun equals(other: Any?): Boolean = legacyPayload == other
    override fun hashCode(): Int = legacyPayload.hashCode()
    override fun toString(): String = legacyPayload.toString()
}
