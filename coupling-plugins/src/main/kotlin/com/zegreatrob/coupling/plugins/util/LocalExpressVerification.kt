package com.zegreatrob.coupling.plugins.util

import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.attributes.Attribute
import org.gradle.api.provider.Provider

val localExpressRuntimeAttribute: Attribute<String> = Attribute.of("com.zegreatrob.local-express-runtime", String::class.java)

val localExpressSuites = listOf(":sdk:jsNodeTest", ":sdk:jvmTest", ":e2e:e2eRun")

fun Project.localExpressSelection(): Provider<Boolean> {
    val arguments = gradle.startParameter.taskNames
    // Gradle includes task options and their values in startParameter.taskNames.
    val requestedTasks = arguments.filterIndexed { index, argument ->
        argument != "--tests" && !argument.startsWith("--tests=") && argument != "--rerun" &&
            arguments.getOrNull(index - 1) != "--tests"
    }
    return providers.gradleProperty("couplingLocalExpress").map {
        require(requestedTasks.isNotEmpty() && requestedTasks.all { it == ":localExpressTest" || it in localExpressSuites }) {
            "Use -PcouplingLocalExpress with :localExpressTest or one of $localExpressSuites only."
        }
        true
    }.orElse(
        providers.provider {
            require(requestedTasks.none { it.removePrefix(":") == "localExpressTest" }) { "Run :localExpressTest with -PcouplingLocalExpress." }
            false
        },
    )
}

fun Task.useCouplingTestBackend(localExpress: Provider<Boolean>) {
    dependsOn(":couplingTestBackend")
    inputs.property("localExpress", localExpress)
    // Caching varies by invocation of the same runner; a task-type annotation would also change the default suite.
    outputs.doNotCacheIf("Live local Express comparison") { localExpress.get() }
    outputs.upToDateWhen { !localExpress.get() }
}
