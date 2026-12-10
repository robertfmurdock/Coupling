package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.wrapper.playwright.Page
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.await
import kotlinx.coroutines.withContext
import kotlin.js.Promise
import kotlin.js.json

private const val REDACTED = "[redacted]"
private val credentialHeaders = setOf("authorization", "proxy-authorization", "cookie", "set-cookie")

internal fun configuredTracePath(): String? = Process.getEnv("JSMINTS_PLAYWRIGHT_TRACE_DIRECTORY")
    ?.let { TracePath.join(it, "${TraceCrypto.randomUUID()}.zip") }

/**
 * Records [block] and, if it fails, retains a trace at [tracePath] with credential headers, cookies and every
 * [secrets] value removed. The raw recording stays in a staging directory under [stagingParent] and is always
 * deleted, so a capture or sanitization failure leaves no archive behind.
 */
internal suspend fun <T> withShareableTrace(
    page: Page,
    secrets: Set<String>,
    tracePath: String?,
    stagingParent: String = TraceOs.tmpdir(),
    block: suspend () -> T,
): T {
    if (tracePath == null) return block()
    val recording = ShareableTraceRecording.start(page, secrets, tracePath, stagingParent)
    val result = try {
        block()
    } catch (failure: Throwable) {
        withContext(NonCancellable) {
            runCatching { recording.finish(failed = true) }.exceptionOrNull()?.let(failure::addSuppressed)
        }
        throw failure
    }
    recording.finish(failed = false)
    return result
}

/** A trace recording on [page]'s context whose retention is decided once the outcome is known. */
internal class ShareableTraceRecording private constructor(
    private val tracing: dynamic,
    private val secrets: List<String>,
    private val tracePath: String,
    private val stagingParent: String,
) {
    /** Retains a sanitized archive at the trace path if [failed]; otherwise discards the recording. */
    suspend fun finish(failed: Boolean) {
        if (failed) {
            retainShareableTrace(tracing, secrets, tracePath, stagingParent)
            println("Playwright trace: $tracePath")
        } else {
            tracing.stop().unsafeCast<Promise<Unit>>().await()
        }
    }

    companion object {
        suspend fun start(
            page: Page,
            secrets: Set<String>,
            tracePath: String,
            stagingParent: String = TraceOs.tmpdir(),
        ): ShareableTraceRecording {
            // Native tracing: JSMints 6.14.41 cannot delay its recording. Once Kotlin is unpinned, upgrade JSMints
            // and replace these calls with 6.17.0's page.context.startTracing() and stopTracing(path). Keep JSMints'
            // own failure retention off, since it would write the raw archive to the uploadable trace directory.
            val tracing = page.native.asDynamic().context().tracing
            tracing.start(json("screenshots" to true, "snapshots" to true)).unsafeCast<Promise<Unit>>().await()
            return ShareableTraceRecording(tracing, secrets.filter(String::isNotBlank), tracePath, stagingParent)
        }
    }
}

private suspend fun retainShareableTrace(tracing: dynamic, secrets: List<String>, tracePath: String, stagingParent: String) {
    val staging = TraceFiles.mkdtemp(TracePath.join(stagingParent, "coupling-trace-")).await()
    try {
        val raw = TracePath.join(staging, "raw.zip")
        tracing.stop(json("path" to raw)).unsafeCast<Promise<Unit>>().await()
        val shareable = sanitizeTrace(TraceFiles.readFile(raw).await(), secrets)
        TraceFiles.mkdir(TracePath.dirname(tracePath), json("recursive" to true)).await()
        TraceFiles.writeFile(tracePath, shareable).await()
    } finally {
        TraceFiles.rm(staging, json("recursive" to true, "force" to true)).await()
    }
}

private suspend fun sanitizeTrace(archive: TraceBuffer, secrets: List<String>): TraceBuffer {
    val zip = JSZip.loadAsync(archive).await()
    zip.filter { _, entry -> !entry.dir }.forEach { entry ->
        val content = entry.async("nodebuffer").await()
        val isNetwork = entry.name.endsWith(".network")
        if (isNetwork || secrets.any(content::includes)) {
            val text = content.toString("utf8").let { if (isNetwork) redactCredentialHeaders(it) else it }
            zip.file(entry.name, secrets.fold(text) { redacted, secret -> redacted.replace(secret, REDACTED) })
        }
    }
    return zip.generateAsync(json("type" to "nodebuffer", "compression" to "DEFLATE")).await()
}

private fun redactCredentialHeaders(network: String) = network.lineSequence().joinToString("\n") { line ->
    if (line.isBlank()) {
        line
    } else {
        val event = JSON.parse<NetworkEvent>(line)
        listOfNotNull(event.snapshot?.request, event.snapshot?.response).forEach { message ->
            message.headers?.filter { it.name.lowercase() in credentialHeaders }?.forEach { it.value = REDACTED }
            message.cookies?.forEach { it.value = REDACTED }
        }
        JSON.stringify(event)
    }
}

private external interface NetworkEvent {
    val snapshot: NetworkSnapshot?
}

private external interface NetworkSnapshot {
    val request: HttpMessage?
    val response: HttpMessage?
}

private external interface HttpMessage {
    val headers: Array<HttpField>?
    val cookies: Array<HttpField>?
}

private external interface HttpField {
    val name: String
    var value: String
}
