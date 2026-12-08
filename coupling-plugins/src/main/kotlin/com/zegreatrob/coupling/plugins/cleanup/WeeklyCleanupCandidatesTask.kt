package com.zegreatrob.coupling.plugins.cleanup

import com.zegreatrob.coupling.plugins.util.parsePlanEnv
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.time.LocalDate

abstract class WeeklyCleanupCandidatesTask : DefaultTask() {
    @get:Internal
    abstract val planFilePath: Property<String>

    @get:Internal
    abstract val outputFilePath: Property<String>

    @get:Internal
    abstract val historyFilePath: Property<String>

    @get:Internal
    abstract val gateFilePath: Property<String>

    @get:Internal
    abstract val repositoryRoot: DirectoryProperty

    @TaskAction
    fun generateCandidates() {
        val plan = File(planFilePath.get()).parsePlanEnv()
        val focus = plan["FOCUS"] ?: throw GradleException("Missing FOCUS in plan file")
        val strategy = plan["STRATEGY"] ?: "dead-code"
        val rootDir = repositoryRoot.get().asFile
        val focusDir = rootDir.resolve(focus)
        if (!focusDir.exists()) throw GradleException("Focus directory does not exist: ${focusDir.absolutePath}")
        val finalVerdicts = setOf(
            "verified-in-use", "deleted", "skipped",
            "test-grooming-deleted", "test-grooming-revert", "test-grooming-gap",
            "test-grooming-move-candidate", "test-grooming-orphan", "verified-anchor-or-variation", "fixed",
        )

        fun settledBaseNames(): Set<String> {
            val resolvedHistoryPath = historyFilePath.get()
            if (resolvedHistoryPath.isBlank()) return emptySet()
            val historyFile = File(resolvedHistoryPath)
            if (!historyFile.exists()) return emptySet()
            val cutoff = LocalDate.now().minusMonths(3)
            val sectionDateRegex = Regex("""^## (\d{4}-\d{2}-\d{2})""")
            return historyFile.readLines()
                .fold(listOf<Pair<LocalDate?, List<String>>>()) { sections, line ->
                    val dateMatch = sectionDateRegex.find(line)
                    if (dateMatch != null) {
                        sections + (LocalDate.parse(dateMatch.groupValues[1]) to emptyList())
                    } else {
                        val (date, lines) = sections.lastOrNull() ?: (null to emptyList<String>())
                        sections.dropLast(1) + (date to (lines + line))
                    }
                }
                .filter { (date, _) -> date != null && !date.isBefore(cutoff) }
                .flatMap { (_, lines) -> lines }
                .filter { it.trimStart().startsWith("- ") }
                .filter { finalVerdicts.any { verdict -> it.contains(": $verdict") } }
                .map { it.trimStart().removePrefix("- ").substringBefore(":").trim() }
                .filter { it.isNotBlank() }
                .toSet()
        }

        fun File.isDiscoveredByTestRunner() = nameWithoutExtension.endsWith("Test")

        val settledBaseNames = settledBaseNames()
        val focusFiles = kotlinSourceFiles(focusDir)
            .filter { it.extension == "kt" }
            .filterNot { it.name in settledBaseNames }
            .toList()
        val candidateLines: List<String>
        val candidateHeaders: List<String>
        val emptyMessage: String

        fun List<File>.bySizeAscending() = sortedBy { it.length() }
            .map { "- ${it.relativeTo(rootDir).path} (${it.length()} bytes)" }

        when (strategy) {
            "test-grooming" -> {
                candidateLines = focusFiles.filter { it.isDiscoveredByTestRunner() }.bySizeAscending()
                candidateHeaders = listOf(
                    "# Weekly Cleanup Test-Grooming Candidates",
                    "# Focus: $focus",
                    "# Ranked by file size ascending",
                    "# All test files in focus area — evaluate for architectural placement",
                )
                emptyMessage = "(no test files found in focus area)"
            }

            "build-warnings" -> {
                val buildLogPath = plan["BUILD_LOG_FILE"] ?: throw GradleException("Missing BUILD_LOG_FILE in plan file")
                val buildLog = File(buildLogPath)
                if (!buildLog.exists()) {
                    throw GradleException("Baseline build log not found: $buildLogPath. Run ./gradlew check --warning-mode all and tee its output there first.")
                }
                candidateLines = buildWarningCandidates(buildLog.readLines(), rootDir.absolutePath)
                    .filterNot { it.id in settledBaseNames }
                    .map { "- ${it.id}: ${it.text}" }
                candidateHeaders = listOf(
                    "# Weekly Cleanup Build-Warning Candidates",
                    "# Parsed from the baseline ./gradlew check --warning-mode all output",
                    "# Warnings in generated sources are omitted",
                )
                emptyMessage = "(no build warnings found in the baseline build)"
            }

            else -> {
                candidateLines = deadCodeCandidates(focusFiles, kotlinSourceFiles(rootDir)).bySizeAscending()
                candidateHeaders = listOf(
                    "# Weekly Cleanup Dead-Code Candidates",
                    "# Focus: $focus",
                    "# Ranked by file size ascending (lowest blast radius first)",
                    "# Files whose non-private top-level declaration names occur in no other Kotlin source",
                )
                emptyMessage = "(no unreferenced files found in focus area)"
            }
        }

        val out = File(outputFilePath.get())
        out.parentFile.mkdirs()
        out.writeText(
            buildString {
                candidateHeaders.forEach(::appendLine)
                appendLine()
                if (candidateLines.isEmpty()) appendLine(emptyMessage) else candidateLines.forEach(::appendLine)
            },
        )
        val agentRequired = weeklyCleanupAgentRequired(strategy, candidateLines.size)
        File(gateFilePath.get()).writeText(
            buildString {
                appendLine("CANDIDATE_COUNT=${candidateLines.size}")
                appendLine("AGENT_REQUIRED=$agentRequired")
            },
        )
        logger.lifecycle("Weekly cleanup agent required: $agentRequired ($strategy)")
        logger.lifecycle("Wrote weekly cleanup candidates: ${out.absolutePath} (${candidateLines.size} candidates)")
    }
}
