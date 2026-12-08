package com.zegreatrob.coupling.plugins.deploy

import com.zegreatrob.testmints.setup
import org.gradle.testkit.runner.GradleRunner
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CliDownloadPublicationTest {
    @Test
    fun `new release publishes each download create-only and preserves older releases`() = setup(World(version = "1.2.4")) {
        prepare()
        objects.resolve("coupling-cli/1.2.3").mkdirs()
        objects.resolve("coupling-cli/1.2.3/coupling-cli.tgz").writeText("old jvm")
    } exercise {
        publish().build()
    } verify {
        assertEquals("jvm archive", publishedJvm.readText())
        assertEquals("js archive", publishedJs.readText())
        assertEquals("old jvm", objects.resolve("coupling-cli/1.2.3/coupling-cli.tgz").readText())
        val puts = commands().filter { it.startsWith("s3api put-object") }
        assertEquals(2, puts.size, puts.toString())
        assertTrue(puts.all { it.contains("--if-none-match *") && it.contains("--content-type application/gzip") }, puts.toString())
    }

    @Test
    fun `retrying a release with identical downloads reuses the published objects`() = setup(World()) {
        prepare()
        publishedJvm.writeText("jvm archive")
        publishedJs.writeText("js archive")
    } exercise {
        publish().build()
    } verify {
        assertEquals("jvm archive", publishedJvm.readText())
        assertEquals("js archive", publishedJs.readText())
    }

    @Test
    fun `a different download at a published version fails and keeps the published object`() = setup(World()) {
        prepare()
        publishedJvm.writeText("previously published jvm")
    } exercise {
        publish().buildAndFail()
    } verify { result ->
        assertTrue(result.output.contains("Unable to publish immutable object coupling-cli/$version/coupling-cli.tgz"), result.output)
        assertEquals("previously published jvm", publishedJvm.readText())
    }

    @Test
    fun `a download that differs from the verified bytes is not published`() = setup(World()) {
        prepare()
        directory.resolve("downloads/coupling-cli.tgz").writeText("replaced after verification")
    } exercise {
        publish().buildAndFail()
    } verify { result ->
        assertTrue(result.output.contains("CLI downloads differ from the verified downloads"), result.output)
        assertTrue(commands().none { it.startsWith("s3api put-object") })
    }

    @Test
    fun `a rejected put fails even when the published bytes match, unless it is a precondition failure`() = setup(World()) {
        prepare()
        publishedJvm.writeText("jvm archive")
        publishedJs.writeText("js archive")
        directory.resolve("deny-put").writeText("")
    } exercise {
        publish().buildAndFail()
    } verify { result ->
        assertTrue(result.output.contains("Unable to publish immutable object coupling-cli/$version/coupling-cli-js.tgz"), result.output)
        assertTrue(result.output.contains("AccessDenied"), result.output)
    }

    private class World(val version: String = "1.2.3") : AutoCloseable {
        val directory = Files.createTempDirectory("cli-download-publication-test").toFile().canonicalFile
        val objects = directory.resolve("objects")
        val publishedJvm = objects.resolve("coupling-cli/$version/coupling-cli.tgz")
        val publishedJs = objects.resolve("coupling-cli/$version/coupling-cli-js.tgz")

        fun prepare() {
            directory.resolve("settings.gradle.kts").writeText("rootProject.name = \"cli-publication-fixture\"")
            directory.resolve("build.gradle.kts").writeText(
                """
                import com.zegreatrob.coupling.plugins.deploy.CliDownloadPublicationTask
                plugins { id("com.zegreatrob.coupling.plugins.linter") }
                tasks.register<CliDownloadPublicationTask>("publishCliDownloads") {
                    sourceDirectory.set(layout.projectDirectory.dir("downloads"))
                    bucket.set("bucket")
                    version.set("$version")
                    awsExecutable.set(layout.projectDirectory.file("aws").asFile.absolutePath)
                    verifiedDownloads.set(layout.projectDirectory.file("verified-cli-downloads.txt"))
                }
                """.trimIndent(),
            )
            directory.resolve("downloads").mkdirs()
            directory.resolve("downloads/coupling-cli.tgz").writeText("jvm archive")
            directory.resolve("downloads/coupling-cli-js.tgz").writeText("js archive")
            directory.resolve("verified-cli-downloads.txt").writeText(cliDownloadsRecord(directory.resolve("downloads")))
            publishedJvm.parentFile.mkdirs()
            writeFakeAws(directory)
        }

        fun publish(): GradleRunner = GradleRunner.create().withProjectDir(directory).withPluginClasspath()
            .withArguments("publishCliDownloads")

        fun commands(): List<String> = directory.resolve("commands").takeIf { it.exists() }?.readLines().orEmpty()

        override fun close() {
            directory.deleteRecursively()
        }
    }
}
