package com.zegreatrob.coupling.plugins.testlogging

import org.gradle.api.Project
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters
import java.util.UUID

abstract class TestRunIdentifier : BuildService<BuildServiceParameters.None> {
    val value: String = UUID.randomUUID().toString()
}

fun Project.testRunIdentifier() = gradle.sharedServices.registerIfAbsent(
    "couplingTestRunIdentifier",
    TestRunIdentifier::class.java,
) {}
