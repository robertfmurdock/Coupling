package com.zegreatrob.coupling.plugins.deploy

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayOutputStream
import javax.inject.Inject

/**
 * Checks the CLI downloads a release uploads: exactly the expected archives, with a JVM CLI that runs and reports the
 * build version on the given Java runtime.
 */
@DisableCachingByDefault(because = "Runs the packaged CLI; the check is cheap and has no outputs to reuse.")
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
        execOperations.exec {
            environment = environment.filterKeys { !it.startsWith("COUPLING_") }
            environment("JAVA_HOME", javaLauncher.get().metadata.installationPath.asFile.absolutePath)
            commandLine(launcher.absolutePath, "--version")
            standardOutput = output
        }
        val reported = output.toString().trim()
        val expectedOutput = "coupling-cli version ${expectedVersion.get()}"
        check(reported == expectedOutput) { "JVM CLI download must report $expectedOutput, got: $reported" }
    }
}
