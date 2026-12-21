package com.zegreatrob.coupling.plugins.deploy

import java.io.File

private val stages = listOf("sandbox", "prerelease", "prod")

internal class EndpointDeployment(
    private val directory: File,
    run: String,
    private val aws: (List<String>) -> String,
    private val report: (String) -> Unit,
    backup: (String, String) -> Unit,
    private val health: (String) -> Unit,
) {
    private val updates = StackUpdates(run, aws, report, backup)

    fun preview(): List<StackPlan> {
        val results = stages.map { stage ->
            runCatching {
                val template = directory.resolve("$stage.json")
                updates.preview(stage, "coupling-endpoints-$stage", listOf("--template-body", "file://${template.absolutePath}"))
            }.onFailure { report("### coupling-endpoints-$stage failed\n\n${it.message}") }
        }
        return results.mapNotNull { it.getOrThrow() }
    }

    fun apply(plan: StackPlan) {
        val stage = plan.stage
        require(stage in stages)
        val before = updates.apply(plan, "coupling-endpoints-$stage")
        verifyEndpoints(directory.resolve("$stage.json"), before, aws)
        health(before.getValue("RestDomain"))
        report("### $stage verified\n\n`${plan.arn}`")
    }
}
