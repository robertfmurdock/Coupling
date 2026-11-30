package com.zegreatrob.coupling.server.express.middleware

import com.zegreatrob.coupling.server.external.express.Request
import com.zegreatrob.coupling.server.external.express.Response
import com.zegreatrob.testmints.setup
import kotlin.js.json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.uuid.Uuid

class TracerTest {
    @Test
    fun propagatesTheSdkRequestId() = setup(object {
        val id = Uuid.random()
        val request = requestWithId(id.toString())
    }) exercise {
        traceSeenByNext(request)
    } verify { traceId ->
        assertEquals(id.toString(), traceId.toString())
        assertIs<Uuid>(traceId)
    }

    @Test
    fun replacesUnstructuredRequestIdsWithDistinctGeneratedIds() = setup(object {
        val first = requestWithId("client-supplied-non-uuid")
        val second = requestWithId("client-supplied-non-uuid")
        val missing = requestWithId(null)
    }) exercise {
        listOf(first, second, missing).map(::traceSeenByNext)
    } verify { traceIds ->
        traceIds.forEach { assertIs<Uuid>(it) }
        assertEquals(3, traceIds.toSet().size)
    }

    private fun requestWithId(id: String?) = json(
        "get" to { name: String -> if (name.equals("X-Request-ID", ignoreCase = true)) id else null },
    ).unsafeCast<Request>()

    private fun traceSeenByNext(request: Request): Uuid? {
        var traceId: Uuid? = null
        tracer()(request, json().unsafeCast<Response>()) { traceId = request.traceId }
        return traceId
    }
}
