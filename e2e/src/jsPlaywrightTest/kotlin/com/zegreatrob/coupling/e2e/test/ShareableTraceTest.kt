package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.playwright.withPlaywrightPage
import kotlinx.coroutines.await
import kotlin.js.Promise
import kotlin.js.json
import kotlin.test.Test

class ShareableTraceTest {
    @Test
    fun finishingAFailedRecordingRetainsDiagnosticsWithoutCredentials() = asyncSetup(object {
        val knownSecret = "known-sentinel-${TraceCrypto.randomUUID()}"
        val headerSecret = "header-sentinel-${TraceCrypto.randomUUID()}"
        val cookieSecret = "cookie-sentinel-${TraceCrypto.randomUUID()}"
        lateinit var staging: String
        lateinit var tracePath: String
    }) {
        staging = TraceFiles.mkdtemp(TracePath.join(TraceOs.tmpdir(), "coupling-trace-staging-")).await()
        tracePath = TracePath.join(TraceFiles.mkdtemp(TracePath.join(TraceOs.tmpdir(), "coupling-trace-")).await(), "trace.zip")
    } exercise {
        withPlaywrightPage(failureTracePath = null) { page ->
            val context = page.native.asDynamic().context()
            context.addCookies(arrayOf(json("name" to "session", "value" to cookieSecret, "url" to "https://localhost/")))
                .unsafeCast<Promise<Unit>>().await()
            page.native.asDynamic().setExtraHTTPHeaders(json("authorization" to "Bearer $headerSecret"))
                .unsafeCast<Promise<Unit>>().await()
            val servePage: (dynamic) -> Promise<Unit> = { route ->
                route.fulfill(json("status" to 200, "contentType" to "text/html", "body" to "<p>Trace page</p>"))
            }
            val acceptProbe: (dynamic) -> Promise<Unit> = { route -> route.fulfill(json("status" to 204)) }
            page.native.asDynamic().route("**/trace-page", servePage).unsafeCast<Promise<Unit>>().await()
            page.native.asDynamic().route("**/trace-probe**", acceptProbe).unsafeCast<Promise<Unit>>().await()
            val recording = ShareableTraceRecording.start(page, setOf(knownSecret), tracePath, staging)
            page.goto("/trace-page")
            val sendKnownSecret: (String) -> Promise<Unit> = js(
                """
                (secret) => {
                    console.log('shareable-trace-marker');
                    return fetch('/trace-probe?token=' + secret, { method: 'POST', body: secret }).then(() => undefined);
                }
                """,
            )
            page.native.evaluate(sendKnownSecret, knownSecret).await()
            recording.finish(failed = true)
        }
    } verify {
        val trace = readTrace(tracePath)
        listOf(knownSecret, headerSecret, cookieSecret)
            .filter(trace::contains)
            .assertIsEqualTo(emptyList())
        trace.evidence().assertIsEqualTo(
            TraceEvidence(
                consoleMarker = true,
                probedRequests = listOf(
                    "GET https://localhost/trace-page",
                    "POST https://localhost/trace-probe?token=[redacted]",
                ),
                pageSnapshots = true,
            ),
        )
        TraceFiles.readdir(staging).await().toList()
            .assertIsEqualTo(emptyList())
    }

    @Test
    fun finishingAPassingRecordingLeavesNoArchive() = asyncSetup(object {
        lateinit var traceDirectory: String
    }) {
        traceDirectory = TraceFiles.mkdtemp(TracePath.join(TraceOs.tmpdir(), "coupling-trace-")).await()
    } exercise {
        withPlaywrightPage(failureTracePath = null) { page ->
            val recording = ShareableTraceRecording.start(page, emptySet(), TracePath.join(traceDirectory, "trace.zip"))
            page.goto("/api/health")
            recording.finish(failed = false)
        }
    } verify {
        TraceFiles.readdir(traceDirectory).await().toList()
            .assertIsEqualTo(emptyList())
    }

    @Test
    fun aRetentionFailureLeavesNoArchiveOrStagedRecording() = asyncSetup(object {
        lateinit var staging: String
        lateinit var unwritableTracePath: String
    }) {
        staging = TraceFiles.mkdtemp(TracePath.join(TraceOs.tmpdir(), "coupling-trace-staging-")).await()
        unwritableTracePath = TraceFiles.mkdtemp(TracePath.join(TraceOs.tmpdir(), "coupling-trace-")).await()
    } exercise {
        withPlaywrightPage(failureTracePath = null) { page ->
            val recording = ShareableTraceRecording.start(page, emptySet(), unwritableTracePath, staging)
            page.goto("/api/health")
            runCatching { recording.finish(failed = true) }.exceptionOrNull()
        }
    } verify { retentionFailure ->
        ("EISDIR" in retentionFailure?.message.orEmpty()).assertIsEqualTo(true)
        TraceFiles.readdir(unwritableTracePath).await().toList()
            .assertIsEqualTo(emptyList())
        TraceFiles.readdir(staging).await().toList()
            .assertIsEqualTo(emptyList())
    }
}

private data class TraceEvidence(val consoleMarker: Boolean, val probedRequests: List<String>, val pageSnapshots: Boolean)

private class TraceArchive(val entries: Map<String, TraceBuffer>) {
    fun contains(value: String) = entries.values.any { it.includes(value) }
    private fun text(name: String) = entries[name]?.toString("utf8").orEmpty()

    fun evidence(): TraceEvidence {
        val actions = text("trace.trace")
        val probedRequests = text("trace.network").lineSequence()
            .filter(String::isNotBlank)
            .map { JSON.parse<dynamic>(it).snapshot.request }
            .map { "${it.method} ${it.url}" }
            .filter { "/trace-p" in it }
            .distinct()
            .sorted()
            .toList()
        return TraceEvidence(
            consoleMarker = "shareable-trace-marker" in actions,
            probedRequests = probedRequests,
            pageSnapshots = "\"type\":\"frame-snapshot\"" in actions,
        )
    }
}

private suspend fun readTrace(path: String): TraceArchive {
    val zip = JSZip.loadAsync(TraceFiles.readFile(path).await()).await()
    val entries = zip.filter { _, entry -> !entry.dir }
        .associate { it.name to it.async("nodebuffer").await() }
    return TraceArchive(entries)
}
