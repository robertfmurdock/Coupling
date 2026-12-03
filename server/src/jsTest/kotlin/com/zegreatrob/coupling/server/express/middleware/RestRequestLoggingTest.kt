package com.zegreatrob.coupling.server.express.middleware

import com.zegreatrob.coupling.server.external.express.Request
import com.zegreatrob.coupling.server.external.express.Response
import com.zegreatrob.testmints.async.asyncSetup
import io.github.oshai.kotlinlogging.Appender
import io.github.oshai.kotlinlogging.KLoggingEvent
import io.github.oshai.kotlinlogging.KotlinLoggingConfiguration
import io.github.oshai.kotlinlogging.Level
import kotlinx.coroutines.MainScope
import kotlin.js.json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.uuid.Uuid

class RestRequestLoggingTest {
    @Test
    fun completedRequestsRecordTheGatewayDomainWhenAvailable() = asyncSetup(object {
        val domains = listOf("sandbox.coupling.example", "example.execute-api.us-east-1.amazonaws.com", null)
        val logging = KotlinLoggingConfiguration.direct
        val events = mutableListOf<KLoggingEvent>()
    }) exercise {
        val originalAppender = logging.appender
        logging.appender = object : Appender {
            override fun log(loggingEvent: KLoggingEvent) {
                if (loggingEvent.loggerName == "RequestLogger" && loggingEvent.level == Level.INFO) {
                    events.add(loggingEvent)
                }
            }
        }
        try {
            domains.forEach { domain ->
                val request = json(
                    "requestContext" to domain?.let { json("domainName" to it) },
                    "method" to "GET",
                    "url" to "/api/health",
                    "scope" to MainScope(),
                    "traceId" to Uuid.random(),
                ).unsafeCast<Request>()
                val response = json("statusCode" to 200).unsafeCast<Response>()
                logRequestAsync(request, response) { onFinished -> onFinished() }.join()
            }
        } finally {
            logging.appender = originalAppender
        }
        events.map { it.payload?.get("apiGatewayDomain") }
    } verify { recordedDomains ->
        assertEquals(domains, recordedDomains)
    }
}
