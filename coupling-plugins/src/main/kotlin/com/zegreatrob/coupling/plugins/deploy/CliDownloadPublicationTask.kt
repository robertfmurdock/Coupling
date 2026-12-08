package com.zegreatrob.coupling.plugins.deploy

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

/**
 * Publishes each CLI download archive write-once to `coupling-cli/<version>/<name>`, only if the archives are the ones
 * [VerifyCliDownloadsTask] recorded as verified.
 */
abstract class CliDownloadPublicationTask : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceDirectory: DirectoryProperty

    @get:Input
    abstract val bucket: Property<String>

    @get:Input
    abstract val version: Property<String>

    @get:Input
    abstract val awsExecutable: Property<String>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val verifiedDownloads: RegularFileProperty

    init {
        awsExecutable.convention("aws")
    }

    @TaskAction
    fun publish() {
        val downloads = sourceDirectory.get().asFile
        check(cliDownloadsRecord(downloads) == verifiedDownloads.get().asFile.readText()) {
            "CLI downloads differ from the verified downloads; run verifyCliDownloads on these archives before publishing"
        }
        val objects = ImmutableS3Objects(execOperations, awsExecutable.get(), bucket.get(), temporaryDir)
        downloads.listFiles().orEmpty().filter { it.isFile }.sortedBy { it.name }.forEach { archive ->
            objects.put(archive, "coupling-cli/${version.get()}/${archive.name}", "application/gzip")
        }
    }
}
