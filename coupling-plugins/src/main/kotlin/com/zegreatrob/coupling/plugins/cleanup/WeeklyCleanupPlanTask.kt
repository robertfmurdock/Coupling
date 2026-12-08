package com.zegreatrob.coupling.plugins.cleanup

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale

internal val WEEKLY_CLEANUP_FOCUSES = listOf(
    "client/components",
    "sdk",
    "server/actionz",
    "libraries/model",
    "libraries/repository/core",
    "e2e",
)

internal val WEEKLY_CLEANUP_STRATEGY_ROTATION =
    listOf("dead-code", "build-warnings", "boundary-check", "test-grooming", "suggest-new-strategy")

internal data class WeeklyCleanupRotation(val focus: String, val strategy: String)

internal fun weeklyCleanupRotation(week: Int) = WeeklyCleanupRotation(
    focus = WEEKLY_CLEANUP_FOCUSES[week % WEEKLY_CLEANUP_FOCUSES.size],
    strategy = WEEKLY_CLEANUP_STRATEGY_ROTATION[week / WEEKLY_CLEANUP_FOCUSES.size % WEEKLY_CLEANUP_STRATEGY_ROTATION.size],
)

abstract class WeeklyCleanupPlanTask : DefaultTask() {
    @get:OutputFile
    abstract val outputFilePath: Property<String>

    @get:Input
    abstract val focusOverride: Property<String>

    @get:Input
    abstract val runDateOverride: Property<String>

    @get:Input
    abstract val maxChangedFiles: Property<Int>

    @get:Input
    abstract val maxChangedLines: Property<Int>

    @get:Input
    abstract val strategyOverride: Property<String>

    @get:Input
    abstract val historyFilePath: Property<String>

    @get:Input
    abstract val buildLogFilePath: Property<String>

    @TaskAction
    fun writePlan() {
        fun shellQuote(value: String): String = "'${value.replace("'", "'\"'\"'")}'"
        val resolvedFocusOverride = focusOverride.get().trim()
        val runDate = runDateOverride.get().trim().takeUnless { it.isBlank() }
            ?: LocalDate.now().toString()
        val rotation = weeklyCleanupRotation(LocalDate.now().get(WeekFields.of(Locale.ROOT).weekOfWeekBasedYear()))
        val allowedStrategies = WEEKLY_CLEANUP_STRATEGY_ROTATION.distinct()
        val resolvedStrategyOverride = strategyOverride.get().trim()
        val strategy = if (resolvedStrategyOverride.isNotBlank()) {
            require(allowedStrategies.contains(resolvedStrategyOverride)) {
                "weeklyCleanupStrategyOverride must be one of: ${allowedStrategies.joinToString(", ")}"
            }
            resolvedStrategyOverride
        } else {
            rotation.strategy
        }
        val focus = if (resolvedFocusOverride.isNotBlank()) {
            require(WEEKLY_CLEANUP_FOCUSES.contains(resolvedFocusOverride)) {
                "weeklyCleanupFocusOverride must be one of: ${WEEKLY_CLEANUP_FOCUSES.joinToString(", ")}"
            }
            resolvedFocusOverride
        } else {
            rotation.focus
        }
        val moduleTask = when (focus) {
            "client/components" -> "./gradlew :client:components:check"
            "sdk" -> "./gradlew :sdk:check"
            "server/actionz" -> "./gradlew :server:actionz:check"
            "libraries/model" -> "./gradlew :libraries:model:check"
            "libraries/repository/core" -> "./gradlew :libraries:repository:core:check"
            "e2e" -> "./gradlew :e2e:check"
            else -> throw GradleException("Unsupported focus: $focus")
        }
        val out = File(outputFilePath.get())
        out.parentFile.mkdirs()
        out.writeText(
            buildString {
                appendLine("FOCUS=${shellQuote(focus)}")
                appendLine("RUN_DATE=${shellQuote(runDate)}")
                appendLine("BRANCH=${shellQuote("bot/cleanup/$focus/$runDate")}")
                appendLine("TITLE=${shellQuote("chore(cleanup): $focus architecture-aligned cleanup")}")
                appendLine("MODULE_TASK=${shellQuote(moduleTask)}")
                appendLine("MAX_FILES=${maxChangedFiles.get()}")
                appendLine("MAX_LINES=${maxChangedLines.get()}")
                appendLine("STRATEGY=${shellQuote(strategy)}")
                appendLine("HISTORY_FILE=${shellQuote(historyFilePath.get())}")
                appendLine("BUILD_LOG_FILE=${shellQuote(buildLogFilePath.get())}")
            },
        )
        logger.lifecycle("Wrote weekly cleanup plan: ${out.absolutePath}")
    }
}
