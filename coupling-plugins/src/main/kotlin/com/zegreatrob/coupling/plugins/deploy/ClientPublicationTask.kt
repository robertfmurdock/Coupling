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
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider
import software.amazon.awssdk.core.sync.ResponseTransformer
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.S3Configuration
import software.amazon.awssdk.services.s3.model.ChecksumMode
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.HeadObjectRequest
import java.io.File
import java.net.URI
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

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val currentPairsDirectory: DirectoryProperty

    @get:Input
    abstract val bucket: Property<String>

    @get:Input
    abstract val version: Property<String>

    @get:Input
    abstract val awsExecutable: Property<String>

    @get:Input
    abstract val awsRegion: Property<String>

    @get:Input
    @get:org.gradle.api.tasks.Optional
    abstract val s3Endpoint: Property<String>

    init {
        awsExecutable.convention("aws")
        awsRegion.convention("us-east-1")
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
        S3Client.builder().region(Region.of(awsRegion.get())).serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build()).credentialsProvider(DefaultCredentialsProvider.builder().build()).apply {
            if (s3Endpoint.isPresent) endpointOverride(URI.create(s3Endpoint.get()))
        }.build().use { s3 ->
            val executor = Executors.newFixedThreadPool(8)
            try {
                val checks = assets.walkTopDown().filter { it.isFile }.sortedBy { it.relativeTo(assets).path }.map { asset ->
                    Callable { verifyAsset(s3, asset, "coupling/shared/assets/${asset.relativeTo(assets).invariantSeparatorsPath}") }
                }.toList()
                executor.invokeAll(checks).forEach { it.get() }
            } finally {
                executor.shutdown()
            }
        }
        logger.lifecycle("Client asset verification: ${elapsedSeconds(verificationStarted)} s")
        publishCurrentPairs(objects)
        objects.put(index, "coupling/${version.get()}/index.html", contentType(index))
    }

    private fun publishCurrentPairs(objects: ImmutableS3Objects) {
        val directory = currentPairsDirectory.get().asFile
        val root = "coupling/widgets/current-pairs"
        val files = directory.listFiles().orEmpty()
        val scripts = files.filter { it.extension == "js" }
        require(scripts.isNotEmpty())
        val policy = files.single { it.extension == "txt" }
        for (script in scripts) {
            objects.put(script, "$root/${script.name}", "text/javascript", "no-cache")
        }
        objects.put(policy, "$root/${policy.name}", "text/plain", "no-store")
        for (name in listOf("manifest.json", "manifest.integrity", "board.yaml", "grants.json")) {
            val file = directory.resolve(name)
            objects.put(file, "$root/${version.get()}/$name", contentType(file), "no-cache")
        }
    }

    private fun verifyAsset(s3: S3Client, file: File, key: String) {
        val metadata = s3.headObject(HeadObjectRequest.builder().bucket(bucket.get()).key(key).checksumMode(ChecksumMode.ENABLED).build())
        val expected = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(file.readBytes()))
        val actual = metadata.checksumSHA256()
        val matches = actual == expected || (actual?.contains('-') == true && existingMatches(s3, file, key))
        check(matches && metadata.cacheControl() == "public, max-age=31536000, immutable") {
            "Unable to verify immutable object $key: checksum or cache metadata differs"
        }
    }

    private fun existingMatches(s3: S3Client, file: File, key: String): Boolean {
        val request = GetObjectRequest.builder().bucket(bucket.get()).key(key).build()
        return s3.getObject(request, ResponseTransformer.toBytes()).asByteArray().contentEquals(file.readBytes())
    }
}

private fun elapsedSeconds(started: Long): Long = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - started)

private fun contentType(file: File): String = when (file.extension.lowercase()) {
    "js", "mjs" -> "text/javascript"
    "integrity", "yaml" -> "text/plain"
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
