package com.zegreatrob.coupling.plugins

import com.zegreatrob.coupling.plugins.cleanup.WEEKLY_CLEANUP_HISTORY_FILE_NAME
import com.zegreatrob.coupling.plugins.cleanup.WeeklyCleanupCandidatesTask
import com.zegreatrob.coupling.plugins.cleanup.WeeklyCleanupEvaluateTask
import com.zegreatrob.coupling.plugins.cleanup.WeeklyCleanupPlanTask
import com.zegreatrob.coupling.plugins.cleanup.WeeklyCleanupPublishLedgerTask
import com.zegreatrob.coupling.plugins.cleanup.WeeklyCleanupRenderLogSummaryTask
import com.zegreatrob.coupling.plugins.cleanup.WeeklyCleanupRenderLogTask
import com.zegreatrob.coupling.plugins.cleanup.WeeklyCleanupRenderPromptTask
import com.zegreatrob.coupling.plugins.cleanup.WeeklyCleanupRestoreLedgerTask
import com.zegreatrob.coupling.plugins.cleanup.WeeklyCleanupWriteLogEntryTask

val maxChangedFilesProvider = providers.gradleProperty("weeklyCleanupMaxChangedFiles")
    .map { it.toInt() }
    .orElse(20)
val maxChangedLinesProvider = providers.gradleProperty("weeklyCleanupMaxChangedLines")
    .map { it.toInt() }
    .orElse(400)

val weeklyCleanupDir = rootProject.layout.buildDirectory.dir("weekly-cleanup")
val weeklyCleanupPlanFilePath = weeklyCleanupDir.map { it.file("plan.env").asFile.absolutePath }
val weeklyCleanupPromptFilePath = weeklyCleanupDir.map { it.file("prompt.md").asFile.absolutePath }
val weeklyCleanupEvalFilePath = weeklyCleanupDir.map { it.file("evaluation.env").asFile.absolutePath }
val weeklyCleanupCandidatesFilePath = weeklyCleanupDir.map { it.file("candidates.md").asFile.absolutePath }
val weeklyCleanupGateFilePath = weeklyCleanupDir.map { it.file("candidates.env").asFile.absolutePath }
val weeklyCleanupJsonlFilePath = weeklyCleanupDir.map { it.file("agent-stream.jsonl").asFile.absolutePath }
val weeklyCleanupLogFilePath = weeklyCleanupDir.map { it.file("agent-log.md").asFile.absolutePath }
val weeklyCleanupLogSummaryFilePath = weeklyCleanupDir.map { it.file("agent-log-summary.md").asFile.absolutePath }
val weeklyCleanupLedgerDirPath = weeklyCleanupDir.map { it.dir("ledger").asFile.absolutePath }
val weeklyCleanupHistoryFilePath = weeklyCleanupLedgerDirPath.map { "$it/$WEEKLY_CLEANUP_HISTORY_FILE_NAME" }
val weeklyCleanupBuildLogFilePath = weeklyCleanupDir.map { it.file("baseline-build.log").asFile.absolutePath }
val weeklyCleanupRunId = providers.gradleProperty("weeklyCleanupRunId").orElse("")

tasks {
    val weeklyCleanupPlan = register<WeeklyCleanupPlanTask>("weeklyCleanupPlan") {
        group = "automation"
        description = "Derives weekly cleanup focus and writes plan metadata for local/CI reuse."
        outputFilePath.set(weeklyCleanupPlanFilePath)
        focusOverride.set(providers.gradleProperty("weeklyCleanupFocusOverride").orElse(""))
        runDateOverride.set(providers.gradleProperty("weeklyCleanupRunDateOverride").orElse(""))
        maxChangedFiles.set(maxChangedFilesProvider)
        maxChangedLines.set(maxChangedLinesProvider)
        strategyOverride.set(providers.gradleProperty("weeklyCleanupStrategyOverride").orElse(""))
        historyFilePath.set(weeklyCleanupHistoryFilePath)
        buildLogFilePath.set(weeklyCleanupBuildLogFilePath)
    }

    register<WeeklyCleanupRestoreLedgerTask>("weeklyCleanupRestoreLedger") {
        group = "automation"
        description = "Checks out the weekly cleanup ledger branch (verdict history and agent logs) into the build directory."
        repositoryRoot.set(rootProject.layout.projectDirectory)
        ledgerDirPath.set(weeklyCleanupLedgerDirPath)
    }

    register<WeeklyCleanupPublishLedgerTask>("weeklyCleanupPublishLedger") {
        group = "automation"
        description = "Commits and pushes the weekly cleanup ledger worktree to its branch."
        dependsOn(weeklyCleanupPlan)
        repositoryRoot.set(rootProject.layout.projectDirectory)
        ledgerDirPath.set(weeklyCleanupLedgerDirPath)
        planFilePath.set(weeklyCleanupPlanFilePath)
        runId.set(weeklyCleanupRunId)
    }

    register<WeeklyCleanupRenderPromptTask>("weeklyCleanupRenderPrompt") {
        group = "automation"
        description = "Renders weekly cleanup prompt from harness template + strategy + computed plan."
        dependsOn(weeklyCleanupPlan)
        templateFilePath.set(rootProject.file(".github/weekly-cleanup/agent-prompt-harness.md").absolutePath)
        planFilePath.set(weeklyCleanupPlanFilePath)
        outputFilePath.set(weeklyCleanupPromptFilePath)
        candidatesFilePath.set(weeklyCleanupCandidatesFilePath)
        strategyDirPath.set(rootProject.file("agents.d/context").absolutePath)
    }

    register<WeeklyCleanupCandidatesTask>("weeklyCleanupCandidates") {
        group = "automation"
        description = "Produces a ranked candidate list for the weekly cleanup focus area (strategy-aware)."
        dependsOn(weeklyCleanupPlan)
        planFilePath.set(weeklyCleanupPlanFilePath)
        outputFilePath.set(weeklyCleanupCandidatesFilePath)
        gateFilePath.set(weeklyCleanupGateFilePath)
        historyFilePath.set(weeklyCleanupHistoryFilePath)
        repositoryRoot.set(rootProject.layout.projectDirectory)
    }

    register<WeeklyCleanupEvaluateTask>("weeklyCleanupEvaluate") {
        group = "automation"
        description = "Evaluates weekly cleanup diff against file/line/focus safety gates."
        outputFilePath.set(weeklyCleanupEvalFilePath)
        maxChangedFiles.set(maxChangedFilesProvider)
        maxChangedLines.set(maxChangedLinesProvider)
    }

    val weeklyCleanupRenderLog = register<WeeklyCleanupRenderLogTask>("weeklyCleanupRenderLog") {
        group = "automation"
        description = "Renders agent reasoning log from JSONL stream to human-readable markdown."
        jsonlFilePath.set(weeklyCleanupJsonlFilePath)
        outputFilePath.set(weeklyCleanupLogFilePath)
    }

    register<WeeklyCleanupRenderLogSummaryTask>("weeklyCleanupRenderLogSummary") {
        group = "automation"
        description = "Renders condensed agent log summary (first text block per turn) for PR body injection."
        jsonlFilePath.set(weeklyCleanupJsonlFilePath)
        outputFilePath.set(weeklyCleanupLogSummaryFilePath)
        runId.set(weeklyCleanupRunId)
    }

    register<WeeklyCleanupWriteLogEntryTask>("weeklyCleanupWriteLogEntry") {
        group = "automation"
        description = "Writes the rendered agent log into the weekly cleanup ledger."
        dependsOn(weeklyCleanupRenderLog)
        dependsOn(weeklyCleanupPlan)
        logFilePath.set(weeklyCleanupLogFilePath)
        planFilePath.set(weeklyCleanupPlanFilePath)
        runId.set(weeklyCleanupRunId)
        outputDirPath.set(weeklyCleanupLedgerDirPath.map { "$it/logs" })
    }
}
