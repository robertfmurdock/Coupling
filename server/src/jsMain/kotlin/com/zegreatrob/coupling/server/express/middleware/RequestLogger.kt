package com.zegreatrob.coupling.server.express.middleware

import com.zegreatrob.coupling.logging.StructuredLogFields
import com.zegreatrob.coupling.server.external.express.Request
import com.zegreatrob.coupling.server.external.express.Response
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlin.time.measureTime

private val logger by lazy { KotlinLogging.logger("RequestLogger") }

fun logRequestAsync(request: Request, response: Response, block: (() -> Unit) -> Unit) = request.scope.launch {
    val requestUrl = request.originalUrl ?: request.url
    // WebSocket connect events carry their authentication token in the query string.
    val url = if (request.asDynamic().connectionId != null) requestUrl.substringBefore('?') else requestUrl

    logger.debug {
        mapOf("method" to request.method, "url" to url, "message" to "STARTING", "traceId" to "${request.traceId}")
    }

    val duration = measureTime {
        val deferred = CompletableDeferred<Unit>()
        block { deferred.complete(Unit) }
        deferred.await()
    }

    logger.atInfo {
        message = mapOf(
            "method" to request.method,
            "url" to url,
            "statusCode" to "${response.statusCode}",
            "duration" to "$duration",
            "traceId" to "${request.traceId}",
        ).toString()
        payload = (request.requestContext?.get("domainName") as? String)?.let { domain ->
            StructuredLogFields(mapOf("apiGatewayDomain" to domain, "statusCode" to response.statusCode))
        }
    }
}
