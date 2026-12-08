package com.zegreatrob.coupling.plugins.cleanup

import java.io.File

private val excludedDirectoryNames = setOf("build", "node_modules", ".git", ".gradle", ".kotlin")

private val declarationModifiers = setOf(
    "public", "internal", "private", "protected", "inline", "suspend", "data", "sealed", "enum", "value",
    "abstract", "open", "annotation", "const", "operator", "infix", "tailrec", "external", "expect", "actual",
    "lateinit", "inner", "override", "final",
)

private val declarationKeywords = setOf("fun", "val", "var", "class", "interface", "object", "typealias")

private val leadingAnnotation = Regex("""^@[\w.]+(\([^)]*\))?\s*""")

private val identifier = Regex("""[A-Za-z_][A-Za-z0-9_]*""")

private val entryPointNames = setOf("main")

internal fun kotlinSourceFiles(root: File): List<File> = root.walkTopDown()
    .onEnter { it.name !in excludedDirectoryNames }
    .filter { it.isFile && (it.extension == "kt" || it.extension == "kts") }
    .toList()

internal fun deadCodeCandidates(focusFiles: List<File>, sourceFiles: List<File>): List<File> {
    val filesContainingToken = sourceFiles
        .flatMap { file -> identifier.findAll(file.readText()).map { it.value }.toSet() }
        .groupingBy { it }
        .eachCount()
    return focusFiles
        .filterNot { it.nameWithoutExtension.endsWith("Test") }
        .filter { file ->
            val source = file.readText()
            val names = nonPrivateTopLevelDeclarationNames(source)
            names.isNotEmpty() &&
                names.none { it in entryPointNames } &&
                !source.contains("@JsExport") &&
                !source.contains("@Test") &&
                names.all { (filesContainingToken[it] ?: 0) <= 1 }
        }
}

internal fun nonPrivateTopLevelDeclarationNames(source: String): Set<String> = source.lines()
    .filter { it.isNotEmpty() && !it.first().isWhitespace() && !it.startsWith("@file:") }
    .mapNotNull(::declarationOnLine)
    .filterNot { it.isPrivate }
    .map { it.name }
    .toSet()

private data class Declaration(val name: String, val isPrivate: Boolean)

private fun declarationOnLine(line: String): Declaration? {
    var rest = line
    while (true) {
        val annotation = leadingAnnotation.find(rest) ?: break
        rest = rest.substring(annotation.range.last + 1)
    }
    val words = rest.split(Regex("""\s+"""), limit = 12)
    val modifiers = words.takeWhile { it in declarationModifiers }
    var keywordIndex = modifiers.size
    var keyword = words.getOrNull(keywordIndex) ?: return null
    if (keyword == "fun" && words.getOrNull(keywordIndex + 1) == "interface") {
        keywordIndex++
        keyword = "interface"
    }
    if (keyword !in declarationKeywords) return null
    val afterKeyword = rest.substringAfter(words.subList(0, keywordIndex + 1).joinToString(" ")).trimStart()
    val name = when (keyword) {
        "fun", "val", "var" -> callableName(afterKeyword)
        else -> identifier.find(afterKeyword)?.value
    } ?: return null
    return Declaration(name = name.removeSurrounding("`"), isPrivate = "private" in modifiers)
}

private fun callableName(afterKeyword: String): String? {
    val withoutTypeParameters = if (afterKeyword.startsWith("<")) skipAngleBrackets(afterKeyword) else afterKeyword
    var depth = 0
    val signature = withoutTypeParameters.trimStart().takeWhile { char ->
        when (char) {
            '<' -> depth++
            '>' -> depth--
        }
        depth > 0 || (char != '(' && char != ':' && char != '=' && char != '{' && !char.isWhitespace())
    }
    return signature.substringAfterLast('.').takeIf { it.isNotEmpty() }
}

private fun skipAngleBrackets(text: String): String {
    var depth = 0
    text.forEachIndexed { index, char ->
        when (char) {
            '<' -> depth++
            '>' -> if (--depth == 0) return text.substring(index + 1)
        }
    }
    return text
}
