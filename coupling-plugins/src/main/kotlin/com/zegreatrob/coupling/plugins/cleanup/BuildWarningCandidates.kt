package com.zegreatrob.coupling.plugins.cleanup

import java.security.MessageDigest

internal data class BuildWarning(val id: String, val text: String)

private val ansiEscape = Regex("""\u001B\[[0-9;]*m""")

private val sourcePosition = Regex(""":\d+:\d+\b| \d+:\d+-\d+\b""")

internal fun buildWarningCandidates(logLines: List<String>, repositoryRoot: String): List<BuildWarning> = logLines
    .asSequence()
    .map { it.replace(ansiEscape, "").trim() }
    .filter(::isBuildWarning)
    .filterNot { it.startsWith("w: ") && "/build/" in it }
    .map { it.replace("file://${repositoryRoot.trimEnd('/')}/", "") }
    .distinct()
    .map { BuildWarning(id = warningId(it.replace(sourcePosition, "")), text = it) }
    .toList()

private fun isBuildWarning(line: String) = line.startsWith("w: ") ||
    line.startsWith("WARNING in ") ||
    line.contains("has been deprecated")

private fun warningId(text: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
    return "warning-" + digest.take(4).joinToString("") { "%02x".format(it) }
}
