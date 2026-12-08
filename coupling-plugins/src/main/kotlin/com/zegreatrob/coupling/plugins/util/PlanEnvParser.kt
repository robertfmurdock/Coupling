package com.zegreatrob.coupling.plugins.util

import org.gradle.api.GradleException
import java.io.File

fun File.parsePlanEnv(): Map<String, String> = also {
    if (!exists()) throw GradleException("Weekly cleanup plan not found: $absolutePath. Run weeklyCleanupPlan first.")
}.readLines()
    .filter { it.contains("=") }
    .associate { line ->
        val i = line.indexOf('=')
        line.substring(0, i) to line.substring(i + 1).trim('\'')
    }
