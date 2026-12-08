package com.zegreatrob.coupling.plugins.deploy

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject

/**
 * Checks the CLI downloads a release uploads: exactly the expected archives, with a JVM CLI that runs and reports the
 * build version on the given Java runtime without writing to stderr. Writes the [cliDownloadsRecord] of what it verified, which publication
 * requires.
 */
@CacheableTask
abstract class VerifyCliDownloadsTask : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val downloads: DirectoryProperty

    @get:Input
    abstract val expectedFiles: SetProperty<String>

    @get:Input
    abstract val jvmArchiveName: Property<String>

    @get:Input
    abstract val expectedVersion: Property<String>

    @get:Nested
    abstract val javaLauncher: Property<JavaLauncher>

    @get:OutputFile
    abstract val verifiedDownloads: RegularFileProperty

    @TaskAction
    fun verify() {
        val downloadsDirectory = downloads.get().asFile
        val found = downloadsDirectory.list().orEmpty().sorted()
        val expected = expectedFiles.get().sorted()
        check(found == expected) { "CLI downloads must be exactly $expected, found $found" }

        temporaryDir.deleteRecursively()
        val extracted = temporaryDir.resolve("jvm").apply { mkdirs() }
        execOperations.exec {
            commandLine("tar", "xzf", downloadsDirectory.resolve(jvmArchiveName.get()).absolutePath, "-C", extracted.absolutePath)
        }
        val launcher = extracted.listFiles().orEmpty().singleOrNull()?.resolve("bin/coupling")
        check(launcher != null && launcher.canExecute()) { "JVM CLI download must contain one root directory with bin/coupling" }

        val output = ByteArrayOutputStream()
        val errors = ByteArrayOutputStream()
        execOperations.exec {
            environment = environment.filterKeys { !it.startsWith("COUPLING_") && it != "JAVA_OPTS" }
            environment("JAVA_HOME", javaLauncher.get().metadata.installationPath.asFile.absolutePath)
            commandLine(launcher.absolutePath, "--version")
            standardOutput = output
            errorOutput = errors
        }
        val reported = output.toString(Charsets.UTF_8.name()).trim()
        val expectedOutput = "coupling-cli version ${expectedVersion.get()}"
        check(reported == expectedOutput) { "JVM CLI download must report $expectedOutput, got: $reported" }
        val warnings = errors.toString(Charsets.UTF_8.name()).trim()
        check(warnings.isEmpty()) { "JVM CLI download must not write to stderr, got: $warnings" }

        verifiedDownloads.get().asFile.writeText(cliDownloadsRecord(downloadsDirectory))
    }
}

/** One `<sha256>  <name>` line per file in [directory], sorted by name. */
internal fun cliDownloadsRecord(directory: File): String = directory.listFiles().orEmpty()
    .filter { it.isFile }
    .sortedBy { it.name }
    .joinToString("") { file ->
        val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        "$digest  ${file.name}\n"
    }
