package com.zegreatrob.coupling.plugins.deploy

import com.sun.net.httpserver.HttpServer
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.setup
import org.gradle.testkit.runner.GradleRunner
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Base64
import kotlin.test.Test

class ClientPublicationTest {
    @Test
    fun `asset verification runs concurrently before publishing the index`() = setup(World()) {
        prepare()
        asset.parentFile.resolve("second.js").writeText("asset two")
    } exercise {
        publish().build()
    } verify { result ->
        publishedIndex.readText().assertIsEqualTo(index.readText())
        publishedAsset.parentFile.resolve("second.js").readText().assertIsEqualTo("asset two")
        (maxConcurrentS3Requests.get() > 1).assertIsEqualTo(true)
        result.output.contains("Client asset copy:").assertIsEqualTo(true)
        result.output.contains("Client asset verification:").assertIsEqualTo(true)
    }

    @Test
    fun `concurrent composite checks compare each asset with its own downloaded bytes`() = setup(World()) {
        prepare()
        asset.parentFile.resolve("second.js").writeText("asset two")
        directory.resolve("composite").writeText("")
    } exercise {
        publish().build()
    } verify {
        publishedIndex.readText().assertIsEqualTo(index.readText())
    }

    @Test
    fun `index conflict preserves the published index`() = setup(World()) {
        prepare()
        publishedIndex.writeText("existing index")
    } exercise {
        publish().buildAndFail()
    } verify { result ->
        result.output.contains("Unable to publish immutable object coupling/$version/index.html").assertIsEqualTo(true)
        publishedIndex.readText().assertIsEqualTo("existing index")
        publishedAsset.readText().assertIsEqualTo("asset one")
    }

    @Test
    fun `matching objects allow a retry without downloading the asset`() = setup(World()) {
        prepare()
        publishedIndex.writeText(index.readText())
        publishedAsset.writeText(asset.readText())
    } exercise {
        publish().build()
    } verify {
        publishedIndex.readText().assertIsEqualTo(index.readText())
        publishedAsset.readText().assertIsEqualTo(asset.readText())
        s3GetCount.get().assertIsEqualTo(0)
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
        s3GetCount.get().assertIsEqualTo(1)
    }

    @Test
    fun `asset conflict stops publication before writing the index`() = setup(World()) {
        prepare()
        asset.parentFile.resolve("second.js").writeText("asset two")
        publishedIndex.writeText("existing index")
        publishedAsset.writeText("different asset")
    } exercise {
        publish().buildAndFail()
    } verify { result ->
        result.output.contains("Unable to verify immutable object coupling/shared/assets/app-123.js").assertIsEqualTo(true)
        publishedAsset.readText().assertIsEqualTo("different asset")
        publishedIndex.readText().assertIsEqualTo("existing index")
        commands().none { it.startsWith("s3api put-object") }.assertIsEqualTo(true)
    }

    @Test
    fun `a rebuilt source map keeps the published map and still publishes the index`() = setup(World()) {
        prepare()
        asset.parentFile.resolve("app-123.js.map").writeText("rebuilt map")
        publishedAsset.parentFile.resolve("app-123.js.map").writeText("published map")
    } exercise {
        publish().build()
    } verify {
        publishedAsset.parentFile.resolve("app-123.js.map").readText().assertIsEqualTo("published map")
        publishedIndex.readText().assertIsEqualTo(index.readText())
    }

    @Test
    fun `an asset named like a map without the map extension must still match`() = setup(World()) {
        prepare()
        asset.parentFile.resolve("app-123.map.js").writeText("rebuilt asset")
        publishedAsset.parentFile.resolve("app-123.map.js").writeText("published asset")
    } exercise {
        publish().buildAndFail()
    } verify { result ->
        result.output.contains("Unable to verify immutable object coupling/shared/assets/app-123.map.js").assertIsEqualTo(true)
        publishedIndex.exists().assertIsEqualTo(false)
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
        directory.resolve("objects/coupling/shared/assets/app-456.js").readText().assertIsEqualTo("old asset")
        directory.resolve("objects/coupling/1.2.3/index.html").readText().assertIsEqualTo("old index")
        publishedAsset.readText().assertIsEqualTo(asset.readText())
        publishedIndex.readText().assertIsEqualTo(index.readText())
        val commands = commands()
        commands.any { it.startsWith("s3 cp --recursive ") && it.contains("public, max-age=31536000, immutable") }.assertIsEqualTo(true)
        commands.none { it.contains("coupling/$version/index.html") && it.contains("--cache-control") }.assertIsEqualTo(true)
    }

    @Test
    fun `widget retry preserves shared code and versioned instructions`() = setup(World()) {
        prepare()
        asset.parentFile.resolve("current-pairs-abc.js").writeText("entry")
        publish().build()
    } exercise {
        publish().build()
    } verify {
        val root = directory.resolve("objects/coupling/$version/widgets/current-pairs")
        publishedAsset.parentFile.resolve("current-pairs-abc.js").readText().assertIsEqualTo("entry")
        root.resolve("security.txt").readText().assertIsEqualTo("policy")
        for (name in listOf("index.html", "board.yaml", "grants.json", "manifest.integrity", "manifest.json")) {
            root.resolve(name).readText().assertIsEqualTo(name)
        }
        val puts = commands().filter { it.startsWith("s3api put-object") }
        puts.none { it.contains("/current-pairs/") && it.contains(".js ") }.assertIsEqualTo(true)
        puts.first { it.contains("security.txt") }.contains("--cache-control no-store").assertIsEqualTo(true)
        puts.last().contains("coupling/$version/index.html").assertIsEqualTo(true)
    }

    @Test
    fun `contributors publish their public files and pinned manifest beside current pairs`() = setup(World()) {
        prepare()
    } exercise {
        publish().build()
    } verify {
        contributors.resolve("assets/entry.js").readText().assertIsEqualTo("module")
        contributors.resolve("assets/overlay.png").readText().assertIsEqualTo("artwork")
        contributors.resolve("security.txt").readText().assertIsEqualTo("portrait policy")
        contributors.resolve("manifest.integrity").readText().assertIsEqualTo("pin")
        contributors.resolve("manifest.json").readText().assertIsEqualTo("contributors")
        contributors.resolve("grants.json").exists().assertIsEqualTo(false)
        contributors.resolve("board.yaml").exists().assertIsEqualTo(false)
        existing.readText().assertIsEqualTo("manifest.json")
        val puts = commands().filter { it.startsWith("s3api put-object") && it.contains("/contributors/") }
        puts.first { it.contains("entry.js") }.contains("--content-type text/javascript").assertIsEqualTo(true)
        puts.first { it.contains("overlay.png") }.contains("--content-type image/png").assertIsEqualTo(true)
        puts.last().contains("/contributors/manifest.json").assertIsEqualTo(true)
    }

    @Test
    fun `a conflicting contributor module prevents publishing its manifest and the client index`() = setup(World()) {
        prepare()
        contributors.resolve("assets").mkdirs()
        contributors.resolve("assets/entry.js").writeText("original")
    } exercise {
        publish().buildAndFail()
    } verify { result ->
        result.output.contains("Unable to publish immutable object coupling/$version/widgets/contributors/assets/entry.js").assertIsEqualTo(true)
        contributors.resolve("assets/entry.js").readText().assertIsEqualTo("original")
        contributors.resolve("manifest.json").exists().assertIsEqualTo(false)
        publishedIndex.exists().assertIsEqualTo(false)
    }

    @Test
    fun `a conflicting widget prevents publication of the client index`() = setup(World()) {
        prepare()
        existing.parentFile.mkdirs()
        existing.writeText("original")
    } exercise {
        publish().buildAndFail()
    } verify { result ->
        result.output.contains("Unable to publish immutable object coupling/$version/widgets/current-pairs/manifest.json").assertIsEqualTo(true)
        existing.readText().assertIsEqualTo("original")
        publishedIndex.exists().assertIsEqualTo(false)
    }

    private class World(val version: String = "1.2.3") : AutoCloseable {
        val directory = Files.createTempDirectory("client-publication-test").toFile().canonicalFile
        val existing = directory.resolve("objects/coupling/$version/widgets/current-pairs/manifest.json")
        val contributors = directory.resolve("objects/coupling/$version/widgets/contributors")
        val index = directory.resolve("client/index.html")
        val asset = directory.resolve("client/assets/app-123.js")
        val publishedIndex = directory.resolve("objects/coupling/$version/index.html")
        val publishedAsset = directory.resolve("objects/coupling/shared/assets/app-123.js")
        private var s3Server: HttpServer? = null
        val s3GetCount = java.util.concurrent.atomic.AtomicInteger()
        val activeS3Requests = java.util.concurrent.atomic.AtomicInteger()
        val maxConcurrentS3Requests = java.util.concurrent.atomic.AtomicInteger()
        val s3Endpoint: String get() = "http://127.0.0.1:${s3Server?.address?.port}"

        fun prepare() {
            directory.resolve("settings.gradle.kts").writeText("rootProject.name = \"publication-fixture\"")
            asset.parentFile.mkdirs()
            asset.writeText("asset one")
            index.writeText("new index")
            publishedIndex.parentFile.mkdirs()
            publishedAsset.parentFile.mkdirs()
            val widget = directory.resolve("widget").apply { mkdirs() }
            widget.resolve("security.txt").writeText("policy")
            for (name in listOf("index.html", "board.yaml", "grants.json", "manifest.integrity", "manifest.json")) {
                widget.resolve(name).writeText(name)
            }
            val module = directory.resolve("contributors")
            module.resolve("public/assets").mkdirs()
            module.resolve("public/assets/entry.js").writeText("module")
            module.resolve("public/assets/overlay.png").writeText("artwork")
            module.resolve("public/security.txt").writeText("portrait policy")
            module.resolve("manifest.json").writeText("contributors")
            module.resolve("manifest.integrity").writeText("pin")
            module.resolve("board.yaml").writeText("example")
            module.resolve("grants.json").writeText("example")
            writeFakeAws(directory)
            s3Server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
                executor = java.util.concurrent.Executors.newCachedThreadPool()
                createContext("/") { exchange ->
                    val active = activeS3Requests.incrementAndGet()
                    maxConcurrentS3Requests.updateAndGet { current -> maxOf(current, active) }
                    val key = exchange.requestURI.path.removePrefix("/bucket/")
                    val objectFile = directory.resolve("objects/$key")
                    when (exchange.requestMethod) {
                        "HEAD" -> if (objectFile.isFile) {
                            val checksum = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(objectFile.readBytes()))
                            exchange.responseHeaders.add("x-amz-checksum-sha256", if (directory.resolve("composite").exists()) "$checksum-2" else checksum)
                            exchange.responseHeaders.add("Cache-Control", "public, max-age=31536000, immutable")
                            Thread.sleep(100)
                            exchange.sendResponseHeaders(200, -1)
                        } else {
                            exchange.sendResponseHeaders(404, -1)
                        }

                        "GET" -> if (objectFile.isFile) {
                            s3GetCount.incrementAndGet()
                            val bytes = objectFile.readBytes()
                            exchange.sendResponseHeaders(200, bytes.size.toLong())
                            exchange.responseBody.use { it.write(bytes) }
                        } else {
                            exchange.sendResponseHeaders(404, -1)
                        }
                    }
                    exchange.close()
                    activeS3Requests.decrementAndGet()
                }
                start()
            }
            directory.resolve("build.gradle.kts").writeText(
                """
                import com.zegreatrob.coupling.plugins.deploy.ClientPublicationTask
                plugins { id("com.zegreatrob.coupling.plugins.linter") }
                tasks.register<ClientPublicationTask>("publishClient") {
                    sourceDirectory.set(layout.projectDirectory.dir("client"))
                    currentPairsDirectory.set(layout.projectDirectory.dir("widget"))
                    contributorsDirectory.set(layout.projectDirectory.dir("contributors"))
                    bucket.set("bucket")
                    version.set("$version")
                    awsExecutable.set(layout.projectDirectory.file("aws").asFile.absolutePath)
                    awsRegion.set("us-east-1")
                    s3Endpoint.set("$s3Endpoint")
                }
                """.trimIndent(),
            )
        }

        fun publish(): GradleRunner = GradleRunner.create().withProjectDir(directory).withPluginClasspath()
            .withEnvironment(mapOf("AWS_ACCESS_KEY_ID" to "test", "AWS_SECRET_ACCESS_KEY" to "test", "AWS_EC2_METADATA_DISABLED" to "true"))
            .withArguments("publishClient")

        fun commands(): List<String> = directory.resolve("commands").readLines()

        override fun close() {
            s3Server?.stop(0)
            directory.deleteRecursively()
        }
    }
}
