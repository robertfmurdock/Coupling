package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.wrapper.playwright.Page
import kotlinx.coroutines.await
import kotlin.js.Promise
import kotlin.js.json

/** Applies the WDIO suite's rule that any browser warning or error fails the scenario. */
internal class BrowserLogPolicy private constructor(private val page: Page) {
    private val problems = mutableListOf<String>()
    private val listeners = mutableListOf<Pair<String, (dynamic) -> Unit>>()

    /** Stops recording, so a later test on the same page starts with its own policy. */
    fun stop() {
        listeners.forEach { (event, listener) -> page.native.asDynamic().off(event, listener) }
        listeners.clear()
    }

    private fun on(event: String, listener: (dynamic) -> Unit) {
        page.native.asDynamic().on(event, listener)
        listeners += event to listener
    }

    fun check() {
        val reported = problems.toList()
        problems.clear()
        check(reported.isEmpty()) { "Browser reported warnings or errors: ${JSON.stringify(reported.toTypedArray())}" }
    }

    private fun record(diagnostics: DiagnosticsModule, entry: dynamic) {
        val normalized = diagnostics.normalizeLog(entry)
        if (normalized.level == "WARN" || normalized.level == "ERROR") problems += normalized.message
    }

    companion object {
        suspend fun listen(page: Page): BrowserLogPolicy {
            val diagnostics = importDiagnostics(Process.getEnv("COUPLING_DIAGNOSTICS_MODULE")!!).await()
            val policy = BrowserLogPolicy(page)
            policy.on("console") { message ->
                policy.record(diagnostics, json("text" to message.text(), "level" to message.type()))
            }
            policy.on("pageerror") { error ->
                policy.record(diagnostics, json("text" to "$error", "level" to "error", "type" to "javascript"))
            }
            return policy
        }
    }
}

private external interface DiagnosticsModule {
    fun normalizeLog(entry: dynamic): NormalizedLog
}

private external interface NormalizedLog {
    val level: String
    val message: String
}

private fun importDiagnostics(specifier: String): Promise<DiagnosticsModule> = js("import(specifier)")
