package com.zegreatrob.coupling.testlog.analysis

import kotlin.system.exitProcess

/**
 * Entry point for running validation in a separate, heap-constrained JVM.
 * Prints the report JSON to stdout and exits with the validator's exit code.
 */
object ConstrainedHeapValidateMain {
    @JvmStatic
    fun main(args: Array<String>) {
        val result = TestLogTools.run(TestLogRequest(TestLogCommand.VALIDATE, args.toList()))
        result.outputJson?.let(::println)
        result.errorOutput?.let(System.err::println)
        exitProcess(result.exitCode)
    }
}
