package com.zegreatrob.coupling.plugins.deploy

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
    fun `downloads pass when both archives are present and the JVM CLI reports the build version`() {
        withDownloadsFixture { directory ->
            writeJvmCli(directory.resolve("downloads/coupling-cli.tgz"), reportedVersion = "1.2.3")
            directory.resolve("downloads/coupling-cli-js.tgz").writeText("js")

            val result = runner(directory).withArguments("verifyCliDownloads", "--configuration-cache").build()

            assertEquals(TaskOutcome.SUCCESS, result.task(":verifyCliDownloads")?.outcome, result.output)
        }
    }

    @Test
    fun `downloads fail when the JVM archive the website redirects to is missing`() {
        withDownloadsFixture { directory ->
            directory.resolve("downloads/coupling-cli-js.tgz").writeText("js")

            val result = runner(directory).withArguments("verifyCliDownloads", "--configuration-cache").buildAndFail()

            assertTrue(
                result.output.contains("CLI downloads must be exactly [coupling-cli-js.tgz, coupling-cli.tgz], found [coupling-cli-js.tgz]"),
                result.output,
            )
        }
    }

    @Test
    fun `downloads fail when the JVM CLI does not report the build version`() {
        withDownloadsFixture { directory ->
            writeJvmCli(directory.resolve("downloads/coupling-cli.tgz"), reportedVersion = "unspecified")
            directory.resolve("downloads/coupling-cli-js.tgz").writeText("js")

            val result = runner(directory).withArguments("verifyCliDownloads", "--configuration-cache").buildAndFail()

            assertTrue(
                result.output.contains("JVM CLI download must report coupling-cli version 1.2.3, got: coupling-cli version unspecified"),
                result.output,
            )
        }
    }
}

private fun runner(directory: File): GradleRunner = GradleRunner.create().withProjectDir(directory).withPluginClasspath()

private fun withDownloadsFixture(test: (File) -> Unit) {
    val directory = Files.createTempDirectory("cli-downloads-test").toFile().canonicalFile
    try {
        directory.resolve("downloads").mkdirs()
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
            }
            """.trimIndent(),
        )
        test(directory)
    } finally {
        directory.deleteRecursively()
    }
}

// The stand-in launcher requires JAVA_HOME, as the real start script uses it to choose the runtime.
private fun writeJvmCli(file: File, reportedVersion: String) {
    val launcher = """
        #!/bin/sh
        [ -x "${'$'}JAVA_HOME/bin/java" ] || { echo "JAVA_HOME not set to a Java runtime" >&2; exit 3; }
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
