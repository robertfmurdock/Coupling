package com.zegreatrob.coupling.plugins.docs

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ArchiveOperations
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.HexFormat
import javax.inject.Inject

@DisableCachingByDefault(because = "Local link targets are checked against the current working tree")
abstract class CheckMarkdownLinks : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @get:Inject
    abstract val archiveOperations: ArchiveOperations

    @get:Internal
    abstract val repositoryRoot: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val archive: ConfigurableFileCollection

    @get:Input
    abstract val archiveChecksum: Property<String>

    init {
        group = "verification"
        description = "Checks local links and heading anchors in tracked Markdown with Lychee."
    }

    @TaskAction
    fun checkLinks() {
        val root = repositoryRoot.get().asFile
        val trackedFiles = ByteArrayOutputStream()
        execOperations.exec {
            workingDir(root)
            commandLine("git", "ls-files", "-z", "--", "*.md")
            standardOutput = trackedFiles
        }
        val markdown = trackedFiles.toString(Charsets.UTF_8).split('\u0000').filter(String::isNotEmpty)
        if (markdown.isEmpty()) return

        val archiveFile = archive.singleFile
        val digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(archiveFile.readBytes()))
        if (digest != archiveChecksum.get()) throw GradleException("Unexpected SHA-256 for ${archiveFile.name}")
        val lychee = archiveOperations.tarTree(archiveFile).matching { include("*/lychee") }.singleFile
        if (!lychee.setExecutable(true)) throw GradleException("Could not make Lychee executable: $lychee")

        // ContributionStart.md is rendered in the app, where /graphiql is a route.
        val route = root.resolve("graphiql").toPath().toUri().toASCIIString()
        val routePattern = route.replace(Regex("""[\\.^$*+?()\[\]{}|]""")) { "\\${it.value}" }
        execOperations.exec {
            workingDir(root)
            commandLine(
                lychee, "--offline", "--include-fragments=anchor-only", "--no-progress",
                "--root-dir", root, "--remap", "^$routePattern$ https://coupling.zegreatrob.com/graphiql/",
                "--",
            )
            args(markdown)
        }
    }
}
