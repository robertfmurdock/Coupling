package com.zegreatrob.coupling.plugins.deploy

import com.fasterxml.jackson.databind.ObjectMapper
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.inject.Inject

abstract class ClientPublicationTask : DefaultTask() {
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

    init {
        awsExecutable.convention("aws")
    }

    @TaskAction
    fun publish() {
        val source = sourceDirectory.get().asFile
        val assets = source.resolve("assets")
        require(assets.isDirectory) { "Client build has no assets directory" }
        val index = source.resolve("index.html")
        require(index.isFile) { "Client build has no index.html" }
        val objects = ImmutableS3Objects(execOperations, awsExecutable.get(), bucket.get(), temporaryDir)
        val copyStarted = System.nanoTime()
        execOperations.exec {
            commandLine(
                awsExecutable.get(), "s3", "cp", "--recursive", assets.absolutePath, "s3://${bucket.get()}/coupling/shared/assets/",
                "--no-overwrite", "--checksum-algorithm", "SHA256", "--cache-control", "public, max-age=31536000, immutable",
            )
        }
        logger.lifecycle("Client asset copy: ${elapsedSeconds(copyStarted)} s")
        val verificationStarted = System.nanoTime()
        val executor = Executors.newFixedThreadPool(8)
        try {
            val checks = assets.walkTopDown().filter { it.isFile }.sortedBy { it.relativeTo(assets).path }.map { asset ->
                Callable { verifyAsset(objects, asset, "coupling/shared/assets/${asset.relativeTo(assets).invariantSeparatorsPath}") }
            }.toList()
            executor.invokeAll(checks).forEach { it.get() }
        } finally {
            executor.shutdown()
        }
        logger.lifecycle("Client asset verification: ${elapsedSeconds(verificationStarted)} s")
        objects.put(index, "coupling/${version.get()}/index.html", contentType(index))
    }

    private fun verifyAsset(objects: ImmutableS3Objects, file: File, key: String) {
        val output = ByteArrayOutputStream()
        execOperations.exec {
            commandLine(awsExecutable.get(), "s3api", "head-object", "--bucket", bucket.get(), "--key", key, "--checksum-mode", "ENABLED", "--output", "json")
            standardOutput = output
        }
        val metadata = ObjectMapper().readTree(output.toString(Charsets.UTF_8.name()))
        val expected = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(file.readBytes()))
        val actual = metadata.path("ChecksumSHA256").asText()
        val matches = actual == expected || (actual.contains('-') && objects.existingMatches(file, key))
        check(matches && metadata.path("CacheControl").asText() == "public, max-age=31536000, immutable") {
            "Unable to verify immutable object $key: checksum or cache metadata differs"
        }
    }
}

private fun elapsedSeconds(started: Long): Long = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - started)

private fun contentType(file: File): String = when (file.extension.lowercase()) {
    "js", "mjs" -> "text/javascript"
    "css" -> "text/css"
    "html" -> "text/html"
    "json", "map" -> "application/json"
    "webmanifest" -> "application/manifest+json"
    "svg" -> "image/svg+xml"
    "png" -> "image/png"
    "jpg", "jpeg" -> "image/jpeg"
    "webp" -> "image/webp"
    "ico" -> "image/x-icon"
    "woff2" -> "font/woff2"
    else -> "application/octet-stream"
}
