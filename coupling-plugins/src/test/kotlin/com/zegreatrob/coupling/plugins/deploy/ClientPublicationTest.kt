package com.zegreatrob.coupling.plugins.deploy

import com.zegreatrob.testmints.setup
import org.gradle.testkit.runner.GradleRunner
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClientPublicationTest {
    @Test
    fun `index conflict preserves the published index`() = setup(World()) {
        prepare()
        publishedIndex.writeText("existing index")
    } exercise {
        publish().buildAndFail()
    } verify { result ->
        assertTrue(result.output.contains("Unable to publish immutable object coupling/$version/index.html"), result.output)
        assertEquals("existing index", publishedIndex.readText(), result.output)
        assertEquals("asset one", publishedAsset.readText())
    }

    @Test
    fun `matching objects allow a retry without downloading the asset`() = setup(World()) {
        prepare()
        publishedIndex.writeText(index.readText())
        publishedAsset.writeText(asset.readText())
    } exercise {
        publish().build()
    } verify {
        assertEquals(index.readText(), publishedIndex.readText())
        assertEquals(asset.readText(), publishedAsset.readText())
        assertTrue(commands().none { it.startsWith("s3api get-object") && it.contains("shared/assets/") })
    }

    @Test
    fun `matching asset with a composite checksum is verified by its bytes`() = setup(World()) {
        prepare()
        publishedIndex.writeText(index.readText())
        publishedAsset.writeText(asset.readText())
        directory.resolve("composite").writeText("")
    } exercise {
        publish().build()
    } verify {
        assertTrue(commands().any { it.startsWith("s3api get-object") && it.contains("shared/assets/app-123.js") })
    }

    @Test
    fun `asset conflict stops publication before writing the index`() = setup(World()) {
        prepare()
        publishedIndex.writeText("existing index")
        publishedAsset.writeText("different asset")
    } exercise {
        publish().buildAndFail()
    } verify { result ->
        assertTrue(result.output.contains("Unable to verify immutable object coupling/shared/assets/app-123.js"), result.output)
        assertEquals("different asset", publishedAsset.readText())
        assertEquals("existing index", publishedIndex.readText())
        assertTrue(commands().none { it.startsWith("s3api put-object") })
    }

    @Test
    fun `new release publishes its index and preserves older shared assets`() = setup(World(version = "1.2.4")) {
        prepare()
        val previousAsset = directory.resolve("objects/coupling/shared/assets/app-456.js")
        previousAsset.parentFile.mkdirs()
        previousAsset.writeText("old asset")
        val previousIndex = directory.resolve("objects/coupling/1.2.3/index.html")
        previousIndex.parentFile.mkdirs()
        previousIndex.writeText("old index")
    } exercise {
        publish().build()
    } verify {
        assertEquals("old asset", directory.resolve("objects/coupling/shared/assets/app-456.js").readText())
        assertEquals("old index", directory.resolve("objects/coupling/1.2.3/index.html").readText())
        assertEquals(asset.readText(), publishedAsset.readText())
        assertEquals(index.readText(), publishedIndex.readText())
        val commands = commands()
        assertTrue(commands.any { it.startsWith("s3 cp --recursive ") && it.contains("public, max-age=31536000, immutable") })
        assertTrue(commands.none { it.contains("coupling/$version/index.html") && it.contains("--cache-control") })
    }

    private class World(val version: String = "1.2.3") : AutoCloseable {
        val directory = Files.createTempDirectory("client-publication-test").toFile().canonicalFile
        val index = directory.resolve("client/index.html")
        val asset = directory.resolve("client/assets/app-123.js")
        val publishedIndex = directory.resolve("objects/coupling/$version/index.html")
        val publishedAsset = directory.resolve("objects/coupling/shared/assets/app-123.js")

        fun prepare() {
            directory.resolve("settings.gradle.kts").writeText("rootProject.name = \"publication-fixture\"")
            directory.resolve("build.gradle.kts").writeText(
                """
                import com.zegreatrob.coupling.plugins.deploy.ClientPublicationTask
                plugins { id("com.zegreatrob.coupling.plugins.linter") }
                tasks.register<ClientPublicationTask>("publishClient") {
                    sourceDirectory.set(layout.projectDirectory.dir("client"))
                    bucket.set("bucket")
                    version.set("$version")
                    awsExecutable.set(layout.projectDirectory.file("aws").asFile.absolutePath)
                }
                """.trimIndent(),
            )
            asset.parentFile.mkdirs()
            asset.writeText("asset one")
            index.writeText("new index")
            publishedIndex.parentFile.mkdirs()
            publishedAsset.parentFile.mkdirs()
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
        }

        fun publish(): GradleRunner = GradleRunner.create().withProjectDir(directory).withPluginClasspath()
            .withArguments("publishClient")

        fun commands(): List<String> = directory.resolve("commands").readLines()

        override fun close() {
            directory.deleteRecursively()
        }
    }
}
