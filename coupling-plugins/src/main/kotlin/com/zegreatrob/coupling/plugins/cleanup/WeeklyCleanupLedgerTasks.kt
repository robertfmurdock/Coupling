package com.zegreatrob.coupling.plugins.cleanup

import com.zegreatrob.coupling.plugins.util.parsePlanEnv
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

@DisableCachingByDefault(because = "Synchronizes a git worktree with the remote ledger branch")
abstract class WeeklyCleanupRestoreLedgerTask : DefaultTask() {
    @get:Internal
    abstract val repositoryRoot: DirectoryProperty

    @get:Internal
    abstract val ledgerDirPath: Property<String>

    @TaskAction
    fun restore() {
        val ledger = WeeklyCleanupLedger(repositoryRoot.get().asFile, File(ledgerDirPath.get()))
        ledger.restore()
        logger.lifecycle("Restored weekly cleanup ledger: ${ledger.dir.absolutePath}")
    }
}

@DisableCachingByDefault(because = "Pushes the ledger worktree to the remote ledger branch")
abstract class WeeklyCleanupPublishLedgerTask : DefaultTask() {
    @get:Internal
    abstract val repositoryRoot: DirectoryProperty

    @get:Internal
    abstract val ledgerDirPath: Property<String>

    @get:Internal
    abstract val planFilePath: Property<String>

    @get:Internal
    abstract val runId: Property<String>

    @TaskAction
    fun publish() {
        val plan = File(planFilePath.get()).parsePlanEnv()
        val runDate = plan["RUN_DATE"] ?: throw GradleException("Missing RUN_DATE in plan file")
        val focus = plan["FOCUS"] ?: throw GradleException("Missing FOCUS in plan file")
        val strategy = plan["STRATEGY"] ?: throw GradleException("Missing STRATEGY in plan file")
        val message = "Weekly cleanup $runDate — $focus ($strategy), run ${runId.get()}"
        val ledger = WeeklyCleanupLedger(repositoryRoot.get().asFile, File(ledgerDirPath.get()))
        if (ledger.publish(message)) {
            logger.lifecycle("Published weekly cleanup ledger to $WEEKLY_CLEANUP_LEDGER_BRANCH")
        } else {
            logger.lifecycle("Weekly cleanup ledger unchanged; nothing to publish.")
        }
    }
}
