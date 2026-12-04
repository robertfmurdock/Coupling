package com.zegreatrob.coupling.plugins.deploy

import org.gradle.testkit.runner.GradleRunner
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClientPublicationTest {
    @Test
    fun `publication reuses matching objects and rejects conflicts before replacing the index`() {
        val directory = Files.createTempDirectory("client-publication-test").toFile().canonicalFile
        try {
            directory.resolve("settings.gradle.kts").writeText("rootProject.name = \"publication-fixture\"")
            directory.resolve("build.gradle.kts").writeText(
                """
                import com.zegreatrob.coupling.plugins.deploy.ClientPublicationTask
                plugins { id("com.zegreatrob.coupling.plugins.linter") }
                tasks.register<ClientPublicationTask>("publishClient") {
                    sourceDirectory.set(layout.projectDirectory.dir("client"))
                    bucket.set("bucket")
                    version.set("1.2.3")
                    awsExecutable.set(layout.projectDirectory.file("aws").asFile.absolutePath)
                }
                """.trimIndent(),
            )
            directory.resolve("client").mkdirs()
            directory.resolve("client/assets").mkdirs()
            directory.resolve("client/assets/app-123.js").writeText("asset one")
            directory.resolve("client/index.html").writeText("new index")
            val existing = directory.resolve("objects/coupling/1.2.3/index.html")
            existing.parentFile.mkdirs()
            existing.writeText("existing index")
            directory.resolve("aws").apply {
                writeText(
                    """
                    #!/bin/sh
                    set -eu
                    printf '%s\n' "${'$'}*" >> "${directory.absolutePath}/commands"
                    if [ "${'$'}1 ${'$'}2 ${'$'}3" = "s3 cp --recursive" ]; then
                      shift
                      case " ${'$'}* " in *" --no-overwrite "*) ;; *) exit 42 ;; esac
                      case " ${'$'}* " in *" --checksum-algorithm SHA256 "*) ;; *) exit 42 ;; esac
                      mkdir -p "${directory.absolutePath}/objects/coupling/shared/assets"
                      for file in "${'$'}3"/*; do
                        object="${directory.absolutePath}/objects/coupling/shared/assets/${'$'}(basename "${'$'}file")"
                        [ -e "${'$'}object" ] || cp "${'$'}file" "${'$'}object"
                      done
                      exit 0
                    fi
                    operation="${'$'}2"
                    shift 2
                    conditional=false
                    while [ "${'$'}#" -gt 0 ]; do
                      case "${'$'}1" in
                        --key) key="${'$'}2"; shift 2 ;;
                        --body) body="${'$'}2"; shift 2 ;;
                        --if-none-match) [ "${'$'}2" = "*" ] && conditional=true; shift 2 ;;
                        --bucket|--content-type|--cache-control|--checksum-mode|--output) shift 2 ;;
                        *) output="${'$'}1"; shift ;;
                      esac
                    done
                    object="${directory.absolutePath}/objects/${'$'}key"
                    case "${'$'}operation" in
                      put-object) [ "${'$'}conditional" = false ] || [ ! -e "${'$'}object" ] || { echo PreconditionFailed >&2; exit 1; }; mkdir -p "${'$'}(dirname "${'$'}object")"; cp "${'$'}body" "${'$'}object" ;;
                      get-object) cp "${'$'}object" "${'$'}output" ;;
                      head-object) checksum=${'$'}(openssl dgst -sha256 -binary "${'$'}object" | openssl base64 -A); [ ! -e "${directory.absolutePath}/composite" ] || checksum="${'$'}checksum-2"; printf '{"ChecksumSHA256":"%s","CacheControl":"public, max-age=31536000, immutable"}' "${'$'}checksum" ;;
                      *) exit 42 ;;
                    esac
                    """.trimIndent(),
                )
                setExecutable(true)
            }

            val result = GradleRunner.create().withProjectDir(directory).withPluginClasspath()
                .withArguments("publishClient").buildAndFail()

            assertTrue(result.output.contains("Unable to publish immutable object coupling/1.2.3/index.html"), result.output)
            assertEquals("existing index", existing.readText(), result.output)
            val asset = directory.resolve("objects/coupling/shared/assets/app-123.js")
            assertEquals("asset one", asset.readText())
            assertTrue(directory.resolve("commands").readLines().any { it.startsWith("s3 cp --recursive ") }, result.output)

            directory.resolve("client/index.html").writeText("existing index")
            GradleRunner.create().withProjectDir(directory).withPluginClasspath()
                .withArguments("publishClient").build()
            assertEquals("asset one", asset.readText())
            assertTrue(directory.resolve("commands").readLines().none { it.startsWith("s3api get-object") && it.contains("shared/assets/") })

            val composite = directory.resolve("composite").apply { writeText("") }
            GradleRunner.create().withProjectDir(directory).withPluginClasspath()
                .withArguments("publishClient").build()
            assertTrue(directory.resolve("commands").readLines().any { it.startsWith("s3api get-object") && it.contains("shared/assets/app-123.js") })
            composite.delete()

            directory.resolve("client/assets/app-123.js").writeText("different content")
            val conflict = GradleRunner.create().withProjectDir(directory).withPluginClasspath()
                .withArguments("publishClient").buildAndFail()
            assertTrue(conflict.output.contains("Unable to verify immutable object coupling/shared/assets/app-123.js"), conflict.output)
            assertEquals("asset one", asset.readText())
            assertEquals("existing index", existing.readText())
            directory.resolve("client/assets/app-123.js").delete()
            directory.resolve("client/assets/app-456.js").writeText("different content")
            directory.resolve("client/index.html").writeText("next index")
            val build = directory.resolve("build.gradle.kts")
            build.writeText(build.readText().replace("1.2.3", "1.2.4"))
            GradleRunner.create().withProjectDir(directory).withPluginClasspath()
                .withArguments("publishClient").build()
            assertEquals("asset one", asset.readText())
            assertEquals("different content", directory.resolve("objects/coupling/shared/assets/app-456.js").readText())
            assertEquals("next index", directory.resolve("objects/coupling/1.2.4/index.html").readText())
            val commands = directory.resolve("commands").readLines()
            assertTrue(commands.any { it.startsWith("s3 cp --recursive ") && it.contains("public, max-age=31536000, immutable") })
            assertTrue(commands.none { it.contains("coupling/1.2.3/index.html") && it.contains("--cache-control") })
        } finally {
            directory.deleteRecursively()
        }
    }
}
