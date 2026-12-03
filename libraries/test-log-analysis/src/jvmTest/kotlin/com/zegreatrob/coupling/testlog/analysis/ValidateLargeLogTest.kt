package com.zegreatrob.coupling.testlog.analysis

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.setup
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.bufferedWriter
import kotlin.io.path.createTempFile
import kotlin.io.path.deleteIfExists
import kotlin.io.path.fileSize
import kotlin.test.Test

/**
 * Validates logs larger than the validating JVM's heap, proving memory use does not grow with total input size.
 */
class ValidateLargeLogTest {
    private val mapper = ObjectMapper()

    @Test
    fun `valid log larger than the heap is fully visited and reports a late invalid record`() = setup(object {
        val validRecord =
            """{"type":"TestEnd","timestamp":"2026-04-23T01:02:03Z","run_id":"r1","platform":"jvm","task":":sdk:jvmTest","suite":"com.example.LargeSuite","test":"works","status":"SUCCESS","duration_ms":12}"""
        val validRecordCount = recordsToExceedInputSize(validRecord)
        val file = writeLog { writer ->
            repeat(validRecordCount) { writer.append(validRecord).append('\n') }
            writer.append("not-json-late-record")
        }
    }) exercise {
        validateInConstrainedJvm(file, "--strict")
            .also { file.deleteIfExists() }
    } verify { (exitCode, report) ->
        exitCode.assertIsEqualTo(1)
        report.get("total_lines").asLong().assertIsEqualTo(validRecordCount + 1L)
        report.get("parsed_json_lines").asLong().assertIsEqualTo(validRecordCount.toLong())
        report.get("non_json_lines").asLong().assertIsEqualTo(1L)
        report.get("offenders").map { it.get("line").asLong() to it.get("sample").asText() }
            .assertIsEqualTo(listOf(validRecordCount + 1L to "not-json-late-record"))
    }

    @Test
    fun `invalid-heavy log larger than the heap keeps accurate counts with capped offenders`() = setup(object {
        val missingCoreRecord = """{"type":"TestStart","padding":"${"x".repeat(160)}"}"""
        val invalidRecordCount = recordsToExceedInputSize(missingCoreRecord)
        val file = writeLog { writer ->
            repeat(invalidRecordCount) { writer.append(missingCoreRecord).append('\n') }
        }
    }) exercise {
        validateInConstrainedJvm(file, "--strict", "--max-offenders=3")
            .also { file.deleteIfExists() }
    } verify { (exitCode, report) ->
        exitCode.assertIsEqualTo(1)
        report.get("missing_core_fields").asLong().assertIsEqualTo(invalidRecordCount.toLong())
        report.get("total_violations").asLong().assertIsEqualTo(invalidRecordCount.toLong())
        report.get("failing_violations").asLong().assertIsEqualTo(invalidRecordCount.toLong())
        report.get("offenders").map { it.get("line").asLong() }
            .assertIsEqualTo(listOf(1L, 2L, 3L))
    }

    private fun recordsToExceedInputSize(record: String) = (INPUT_BYTES / (record.length + 1)).toInt() + 1

    private fun writeLog(write: (Appendable) -> Unit): Path = createTempFile(prefix = "validate-large-", suffix = ".jsonl")
        .also { path -> path.bufferedWriter().use(write) }
        .also { path -> check(path.fileSize() > INPUT_BYTES) }

    private fun validateInConstrainedJvm(file: Path, vararg args: String): Pair<Int, JsonNode> {
        val output = createTempFile(prefix = "validate-large-report-", suffix = ".json").toFile()
        val process = ProcessBuilder(
            File(System.getProperty("java.home"), "bin/java").path,
            "-Xmx$HEAP_LIMIT",
            "-cp",
            System.getProperty("java.class.path"),
            ConstrainedHeapValidateMain::class.java.name,
            *args,
            file.toString(),
        )
            .redirectOutput(output)
            .redirectError(ProcessBuilder.Redirect.INHERIT)
            .start()
        check(process.waitFor(2, TimeUnit.MINUTES)) { "constrained validation did not finish" }
        val report = mapper.readTree(output)
            ?: error("constrained validation produced no report (exit ${process.exitValue()})")
        output.delete()
        return process.exitValue() to report
    }

    companion object {
        private const val HEAP_LIMIT = "32m"
        private const val INPUT_BYTES = 64L * 1024 * 1024
    }
}
