package com.zegreatrob.coupling.plugins.cleanup

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeeklyCleanupLedgerTest {
    private val workspace = createTempDirectory("weekly-cleanup-ledger").toFile()
    private val remote = workspace.resolve("remote.git").also { git(workspace, "init", "--bare", "-q", it.path) }

    @Test
    fun `restoring without a published ledger starts an empty history`() {
        val clone = cloneRemote("first")
        val ledger = ledgerFor(clone)

        ledger.restore()

        assertEquals(WEEKLY_CLEANUP_HISTORY_HEADER, ledger.historyFile.readText())
    }

    @Test
    fun `published verdicts are restored by a later run`() {
        val first = ledgerFor(cloneRemote("first")).apply { restore() }
        first.historyFile.appendText("- Unused.kt: deleted — no references\n")
        first.dir.resolve("logs").apply { mkdirs() }.resolve("2026-12-08-sdk.md").writeText("log\n")

        val published = first.publish("Record 2026-12-08 sdk")
        val second = ledgerFor(cloneRemote("second")).apply { restore() }

        assertTrue(published)
        assertEquals(first.historyFile.readText(), second.historyFile.readText())
        assertEquals("log\n", second.dir.resolve("logs/2026-12-08-sdk.md").readText())
    }

    @Test
    fun `publishing an unchanged ledger adds no commit`() {
        val clone = cloneRemote("first")
        ledgerFor(clone).apply { restore() }.publish("Start ledger")
        val ledger = ledgerFor(clone).apply { restore() }

        val published = ledger.publish("Nothing new")

        assertFalse(published)
        assertEquals("1", git(clone, "rev-list", "--count", "origin/$WEEKLY_CLEANUP_LEDGER_BRANCH"))
    }

    @Test
    fun `publishing again after a failed push delivers the earlier commit`() {
        val clone = cloneRemote("first")
        val ledger = ledgerFor(clone).apply { restore() }
        ledger.historyFile.appendText("- Kept.kt: verified-anchor-or-variation — fast variation\n")
        git(clone, "remote", "set-url", "--push", "origin", workspace.resolve("missing.git").path)
        runCatching { ledger.publish("First attempt") }
        git(clone, "remote", "set-url", "--push", "origin", remote.path)

        val published = ledger.publish("Retry")

        assertTrue(published)
        git(clone, "fetch", "-q", "origin")
        assertEquals(
            ledger.historyFile.readText().trim(),
            git(clone, "show", "origin/$WEEKLY_CLEANUP_LEDGER_BRANCH:$WEEKLY_CLEANUP_HISTORY_FILE_NAME"),
        )
    }

    @Test
    fun `restoring again replaces a previous ledger worktree`() {
        val clone = cloneRemote("first")
        ledgerFor(clone).apply { restore() }.historyFile.appendText("- Draft.kt: queued — unpublished\n")

        val ledger = ledgerFor(clone).apply { restore() }

        assertEquals(WEEKLY_CLEANUP_HISTORY_HEADER, ledger.historyFile.readText())
    }

    private fun ledgerFor(clone: File) = WeeklyCleanupLedger(
        repositoryRoot = clone,
        dir = clone.resolve("build/weekly-cleanup/ledger"),
    )

    private fun cloneRemote(name: String): File {
        val clone = workspace.resolve(name)
        if (!clone.exists()) {
            git(workspace, "clone", "-q", remote.path, clone.path)
            git(clone, "config", "user.name", "Test")
            git(clone, "config", "user.email", "test@example.com")
            git(clone, "config", "commit.gpgsign", "false")
            git(clone, "commit", "-q", "--allow-empty", "-m", "main")
            git(clone, "push", "-q", "origin", "HEAD")
        }
        return clone
    }

    private fun git(dir: File, vararg args: String): String {
        val process = ProcessBuilder("git", *args).directory(dir).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText().trim()
        check(process.waitFor() == 0) { "git ${args.joinToString(" ")} failed: $output" }
        return output
    }
}
