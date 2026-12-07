package com.zegreatrob.coupling.plugins.deploy

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.File
import javax.inject.Inject

abstract class S3SyncTask : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceDirectory: DirectoryProperty

    @get:Input
    abstract val destination: Property<String>

    @TaskAction
    fun sync() {
        execOperations.exec {
            commandLine(s3SyncCommand(sourceDirectory.get().asFile, destination.get()))
        }
    }
}

internal fun s3SyncCommand(sourceDirectory: File, destination: String): List<String> = listOf(
    "aws",
    "s3",
    "sync",
    sourceDirectory.absolutePath,
    destination,
)
