package com.zegreatrob.coupling.plugins.deploy

import com.zegreatrob.testmints.setup
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VerifyCliDownloadsTaskTest {
    @Test
    fun `downloads that run and report the build version are recorded as verified`() = setup(World()) {
        prepare()
        writeJvmCli(downloads.resolve("coupling-cli.tgz"), reportedVersion = "1.2.3")
        downloads.resolve("coupling-cli-js.tgz").writeText("js")
    } exercise {
        verify().build()
    } verify { result ->
        assertEquals(TaskOutcome.SUCCESS, result.task(":verifyCliDownloads")?.outcome, result.output)
        assertEquals(cliDownloadsRecord(downloads), record.readText())
    }

    @Test
    fun `downloads fail when the JVM archive the website redirects to is missing`() = setup(World()) {
        prepare()
        downloads.resolve("coupling-cli-js.tgz").writeText("js")
    } exercise {
        verify().buildAndFail()
    } verify { result ->
        assertTrue(
            result.output.contains("CLI downloads must be exactly [coupling-cli-js.tgz, coupling-cli.tgz], found [coupling-cli-js.tgz]"),
            result.output,
        )
    }

    @Test
    fun `downloads fail when an unexpected file would be published`() = setup(World()) {
        prepare()
        writeJvmCli(downloads.resolve("coupling-cli.tgz"), reportedVersion = "1.2.3")
        downloads.resolve("coupling-cli-js.tgz").writeText("js")
        downloads.resolve("stray.tgz").writeText("stray")
    } exercise {
        verify().buildAndFail()
    } verify { result ->
        assertTrue(
            result.output.contains(
                "CLI downloads must be exactly [coupling-cli-js.tgz, coupling-cli.tgz], found [coupling-cli-js.tgz, coupling-cli.tgz, stray.tgz]",
            ),
            result.output,
        )
    }

    @Test
    fun `downloads fail when the JVM CLI does not report the build version`() = setup(World()) {
        prepare()
        writeJvmCli(downloads.resolve("coupling-cli.tgz"), reportedVersion = "unspecified")
        downloads.resolve("coupling-cli-js.tgz").writeText("js")
    } exercise {
        verify().buildAndFail()
    } verify { result ->
        assertTrue(
            result.output.contains("JVM CLI download must report coupling-cli version 1.2.3, got: coupling-cli version unspecified"),
            result.output,
        )
    }

    @Test
    fun `downloads fail when the JVM CLI writes warnings to stderr`() = setup(World()) {
        prepare()
        writeJvmCli(
            downloads.resolve("coupling-cli.tgz"),
            reportedVersion = "1.2.3",
            stderr = "WARNING: A restricted method in java.lang.System has been called",
        )
        downloads.resolve("coupling-cli-js.tgz").writeText("js")
    } exercise {
        verify().buildAndFail()
    } verify { result ->
        assertTrue(
            result.output.contains(
                "JVM CLI download must not write to stderr, got: WARNING: A restricted method in java.lang.System has been called",
            ),
            result.output,
        )
    }

    private class World : AutoCloseable {
        val directory = Files.createTempDirectory("cli-downloads-test").toFile().canonicalFile
        val downloads = directory.resolve("downloads")
        val record = directory.resolve("build/verified-cli-downloads.txt")

        fun prepare() {
            downloads.mkdirs()
            directory.resolve("settings.gradle.kts").writeText("rootProject.name = \"cli-downloads-fixture\"")
            directory.resolve("build.gradle.kts").writeText(
                """
                import com.zegreatrob.coupling.plugins.deploy.VerifyCliDownloadsTask
                plugins {
                    `java-base`
                    id("com.zegreatrob.coupling.plugins.linter")
                }
                tasks.register<VerifyCliDownloadsTask>("verifyCliDownloads") {
                    downloads.set(layout.projectDirectory.dir("downloads"))
                    expectedFiles.set(setOf("coupling-cli.tgz", "coupling-cli-js.tgz"))
                    jvmArchiveName.set("coupling-cli.tgz")
                    expectedVersion.set("1.2.3")
                    javaLauncher.set(
                        javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(JavaVersion.current().majorVersion)) },
                    )
                    verifiedDownloads.set(layout.buildDirectory.file("verified-cli-downloads.txt"))
                }
                """.trimIndent(),
            )
        }

        fun verify(): GradleRunner = GradleRunner.create().withProjectDir(directory).withPluginClasspath()
            .withArguments("verifyCliDownloads", "--configuration-cache")

        override fun close() {
            directory.deleteRecursively()
        }
    }
}

// The stand-in launcher requires JAVA_HOME, as the real start script uses it to choose the runtime.
private fun writeJvmCli(file: File, reportedVersion: String, stderr: String? = null) {
    val launcher = """
        #!/bin/sh
        [ -x "${'$'}JAVA_HOME/bin/java" ] || { echo "JAVA_HOME not set to a Java runtime" >&2; exit 3; }
        ${stderr?.let { "echo '$it' >&2" } ?: ""}
        echo "coupling-cli version $reportedVersion"
    """.trimIndent()
    TarArchiveOutputStream(GZIPOutputStream(file.outputStream())).use { tar ->
        val bytes = launcher.toByteArray()
        tar.putArchiveEntry(
            TarArchiveEntry("coupling-cli/bin/coupling").apply {
                size = bytes.size.toLong()
                mode = "755".toInt(8)
            },
        )
        tar.write(bytes)
        tar.closeArchiveEntry()
    }
}
