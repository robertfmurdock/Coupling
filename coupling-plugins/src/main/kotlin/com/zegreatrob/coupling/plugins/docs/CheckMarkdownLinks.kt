package com.zegreatrob.coupling.plugins.docs

import groovy.json.JsonOutput
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@DisableCachingByDefault(because = "Local link targets are checked against the current working tree")
abstract class CheckMarkdownLinks : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @get:Internal
    abstract val repositoryRoot: DirectoryProperty

    @get:Internal
    abstract val nodeExecutable: Property<String>

    @get:Internal
    abstract val nodeModules: DirectoryProperty

    init {
        group = "verification"
        description = "Checks local links and heading anchors in tracked Markdown with remark-validate-links."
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

        val modules = nodeModules.get().asFile
        // ContributionStart.md is rendered in the app, where /graphiql is a route.
        val route = root.resolve("graphiql").absolutePath
        val routePattern = route.replace(Regex("""[\\.^$*+?()\[\]{}|]""")) { "\\${it.value}" }
        val settings = mapOf(
            // Repository detection checks pinned GitHub blob URLs against the current tree.
            "repository" to false,
            "root" to root.absolutePath,
            "urlConfig" to mapOf("headingPrefix" to "#", "lines" to true),
            "skipPathPatterns" to listOf("^$routePattern$"),
        )
        val plugin = modules.resolve("remark-validate-links/index.js").absolutePath
        val config = temporaryDir.resolve("remarkrc.json")
        config.writeText(JsonOutput.toJson(mapOf("plugins" to listOf(listOf(plugin, settings)))))

        execOperations.exec {
            workingDir(root)
            commandLine(
                nodeExecutable.get(),
                modules.resolve("remark-cli/cli.js"),
                "--rc-path",
                config,
                "--quiet",
                "--frail",
                "--no-color",
                "--no-stdout",
                "--",
            )
            args(markdown)
        }
    }
}
