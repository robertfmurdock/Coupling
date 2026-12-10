@file:Suppress("unused")

package com.zegreatrob.coupling.e2e.test

import kotlin.js.Promise

@JsModule("node:fs/promises")
internal external object TraceFiles {
    fun mkdtemp(prefix: String): Promise<String>
    fun mkdir(path: String, options: dynamic): Promise<Unit>
    fun readFile(path: String): Promise<TraceBuffer>
    fun writeFile(path: String, data: TraceBuffer): Promise<Unit>
    fun readdir(path: String): Promise<Array<String>>
    fun rm(path: String, options: dynamic): Promise<Unit>
}

@JsModule("node:os")
internal external object TraceOs {
    fun tmpdir(): String
}

@JsModule("node:path")
internal external object TracePath {
    fun join(vararg parts: String): String
    fun dirname(path: String): String
}

@JsModule("node:crypto")
internal external object TraceCrypto {
    fun randomUUID(): String
}

@JsName("Buffer")
internal external class TraceBuffer {
    fun includes(value: String): Boolean
    fun toString(encoding: String): String
}

@JsModule("jszip")
internal external class JSZip {
    fun filter(predicate: (String, JSZipEntry) -> Boolean): Array<JSZipEntry>
    fun file(name: String, data: String): JSZip
    fun generateAsync(options: dynamic): Promise<TraceBuffer>

    companion object {
        fun loadAsync(data: TraceBuffer): Promise<JSZip>
    }
}

internal external interface JSZipEntry {
    val name: String
    val dir: Boolean
    fun async(type: String): Promise<TraceBuffer>
}
