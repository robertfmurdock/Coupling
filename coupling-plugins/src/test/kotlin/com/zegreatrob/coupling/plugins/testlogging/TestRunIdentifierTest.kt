package com.zegreatrob.coupling.plugins.testlogging

import com.fasterxml.jackson.databind.ObjectMapper
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class TestRunIdentifierTest {
    @Test
    fun `cached invocations use distinct run identifiers shared by test tasks`() {
        val project = createTempDirectory("test-run-id").toFile()
        project.resolve("settings.gradle.kts").writeText("rootProject.name = \"test-run-id\"\n")
        project.resolve("build.gradle.kts").writeText(
            """
            plugins {
                java
                id("com.zegreatrob.coupling.plugins.testLogging")
            }
            repositories { mavenCentral() }
            dependencies {
                testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
                testRuntimeOnly("org.junit.platform:junit-platform-launcher")
                testRuntimeOnly("org.slf4j:slf4j-simple:2.0.16")
            }
            tasks.register<Test>("otherTest") {
                testClassesDirs = tasks.test.get().testClassesDirs
                classpath = tasks.test.get().classpath
            }
            """.trimIndent(),
        )
        project.resolve("src/test/java/ExampleTest.java").apply {
            parentFile.mkdirs()
            writeText("class ExampleTest { @org.junit.jupiter.api.Test void example() {} }")
        }
        fun run(vararg arguments: String) = GradleRunner.create().withProjectDir(project).withPluginClasspath()
            .withArguments(*arguments, "--configuration-cache").build()
        val log = project.resolve("build/test-output/test.jsonl")
        fun runIds(): Set<String> = log.readLines().mapNotNull {
            ObjectMapper().readTree(it).get("run_id")?.asText()
        }.toSet()

        run("test", "otherTest")
        val first = runIds().single()
        val tasks = log.readLines().mapNotNull { ObjectMapper().readTree(it).get("task")?.asText() }.toSet()
        assertEquals(setOf(":test", ":otherTest"), tasks)
        log.writeText("")
        val secondBuild = run("test", "otherTest", "--rerun-tasks")
        val second = runIds().single()

        assertTrue(secondBuild.output.contains("Reusing configuration cache."), secondBuild.output)
        assertNotEquals(first, second)
        val unchanged = run("test", "otherTest")
        assertEquals(TaskOutcome.UP_TO_DATE, unchanged.task(":test")?.outcome)
        assertEquals(TaskOutcome.UP_TO_DATE, unchanged.task(":otherTest")?.outcome)
    }
}
