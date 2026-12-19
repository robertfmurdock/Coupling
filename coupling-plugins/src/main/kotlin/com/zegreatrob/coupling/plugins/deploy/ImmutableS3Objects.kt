package com.zegreatrob.coupling.plugins.deploy

import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Write-once S3 publication: a key is created once and never overwritten or deleted. Retrying with identical bytes
 * reuses the existing object; different bytes at a published key fail.
 */
internal class ImmutableS3Objects(
    private val execOperations: ExecOperations,
    private val awsExecutable: String,
    private val bucket: String,
    private val scratchDirectory: File,
) {
    fun put(file: File, key: String, contentType: String, cacheControl: String? = null) {
        val error = ByteArrayOutputStream()
        val result = execOperations.exec {
            commandLine(
                awsExecutable, "s3api", "put-object", "--bucket", bucket, "--key", key,
                "--body", file.absolutePath, "--if-none-match", "*", "--content-type", contentType,
            )
            if (cacheControl != null) args("--cache-control", cacheControl)
            isIgnoreExitValue = true
            standardOutput = ByteArrayOutputStream()
            errorOutput = error
        }
        if (result.exitValue == 0) return
        val message = error.toString(Charsets.UTF_8.name())
        check(message.contains("PreconditionFailed") && existingMatches(file, key)) {
            "Unable to publish immutable object $key: $message"
        }
    }

    fun existingMatches(file: File, key: String): Boolean {
        val existing = kotlin.io.path.createTempFile(scratchDirectory.toPath(), "existing-object-", ".tmp").toFile()
        try {
            val readResult = execOperations.exec {
                commandLine(awsExecutable, "s3api", "get-object", "--bucket", bucket, "--key", key, existing.absolutePath)
                isIgnoreExitValue = true
                standardOutput = ByteArrayOutputStream()
                errorOutput = ByteArrayOutputStream()
            }
            return readResult.exitValue == 0 && existing.readBytes().contentEquals(file.readBytes())
        } finally {
            existing.delete()
        }
    }
}
