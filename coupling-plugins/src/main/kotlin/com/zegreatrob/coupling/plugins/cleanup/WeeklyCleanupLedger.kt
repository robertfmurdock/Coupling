package com.zegreatrob.coupling.plugins.cleanup

import org.gradle.api.GradleException
import java.io.File

internal const val WEEKLY_CLEANUP_LEDGER_BRANCH = "weekly-cleanup-ledger"

internal const val WEEKLY_CLEANUP_HISTORY_FILE_NAME = "cleanup-history.md"

internal const val WEEKLY_CLEANUP_HISTORY_HEADER = "# Weekly Cleanup History\n"

internal class WeeklyCleanupLedger(
    private val repositoryRoot: File,
    val dir: File,
    private val remote: String = "origin",
) {
    val historyFile: File get() = dir.resolve(WEEKLY_CLEANUP_HISTORY_FILE_NAME)

    private val branchRef = "refs/heads/$WEEKLY_CLEANUP_LEDGER_BRANCH"

    fun restore() {
        removeWorktree()
        val published = git(repositoryRoot, "ls-remote", "--exit-code", remote, branchRef, allowExit = setOf(2)).exitCode == 0
        if (published) {
            git(repositoryRoot, "fetch", "--quiet", remote, branchRef)
            git(repositoryRoot, "worktree", "add", "--quiet", "--detach", dir.absolutePath, "FETCH_HEAD")
        } else {
            git(repositoryRoot, "branch", "--quiet", "-D", WEEKLY_CLEANUP_LEDGER_BRANCH, allowExit = setOf(1))
            git(repositoryRoot, "worktree", "add", "--quiet", "--orphan", "-b", WEEKLY_CLEANUP_LEDGER_BRANCH, dir.absolutePath)
        }
        if (!historyFile.exists()) historyFile.writeText(WEEKLY_CLEANUP_HISTORY_HEADER)
    }

    fun publish(message: String): Boolean {
        git(dir, "add", "--all")
        if (git(dir, "diff", "--cached", "--quiet", allowExit = setOf(1)).exitCode == 1) {
            git(dir, "commit", "--quiet", "-m", message)
        }
        val localHead = git(dir, "rev-parse", "--verify", "--quiet", "HEAD", allowExit = setOf(1)).output
        val remoteHead = git(dir, "ls-remote", remote, branchRef).output.substringBefore('\t')
        if (localHead.isEmpty() || localHead == remoteHead) return false
        // The ledger branch holds no code, so repository pre-push checks do not apply to it.
        git(dir, "push", "--quiet", "--no-verify", remote, "HEAD:$branchRef")
        return true
    }

    private fun removeWorktree() {
        if (dir.resolve(".git").exists()) {
            git(repositoryRoot, "worktree", "remove", "--force", dir.absolutePath)
        }
        dir.deleteRecursively()
        git(repositoryRoot, "worktree", "prune")
    }

    private data class GitResult(val exitCode: Int, val output: String)

    private fun git(workingDir: File, vararg args: String, allowExit: Set<Int> = emptySet()): GitResult {
        val process = ProcessBuilder("git", *args)
            .directory(workingDir)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText().trim()
        val exitCode = process.waitFor()
        if (exitCode != 0 && exitCode !in allowExit) {
            throw GradleException("git ${args.joinToString(" ")} failed ($exitCode): $output")
        }
        return GitResult(exitCode, output)
    }
}
