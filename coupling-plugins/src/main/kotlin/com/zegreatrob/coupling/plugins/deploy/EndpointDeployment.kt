package com.zegreatrob.coupling.plugins.deploy

import groovy.json.JsonOutput.prettyPrint
import groovy.json.JsonOutput.toJson
import groovy.json.JsonSlurper
import java.io.File

internal data class EndpointPlan(val stage: String, val arn: String, val stackId: String)

private const val prefix = "arn:aws:cloudformation:us-east-1:174159267544"
private const val unchanged = "The submitted information didn't contain changes. Submit different information to create a change set."
private val stages = listOf("sandbox", "prerelease", "prod")

internal fun json(text: String) = JsonSlurper().parseText(text) as Map<*, *>

internal class EndpointDeployment(
    private val directory: File,
    private val run: String,
    private val aws: (List<String>) -> String,
    private val report: (String) -> Unit,
    private val backup: (String, String) -> Unit,
    private val health: (String) -> Unit,
) {
    fun preview(): List<EndpointPlan> {
        val results = stages.map { stage ->
            runCatching { preview(stage) }.onFailure { report("### coupling-endpoints-$stage failed\n\n${it.message}") }
        }
        return results.mapNotNull { it.getOrThrow() }
    }

    private fun preview(stage: String): EndpointPlan? {
        val template = directory.resolve("$stage.json")
        val previous = requireNotNull(json(command(stage, "get-template"))["TemplateBody"])
        backup(stage, if (previous is String) previous else prettyPrint(toJson(previous)))
        val created = json(
            command(
                stage, "create-change-set", "--change-set-name", name(stage),
                "--change-set-type", "UPDATE", "--template-body", "file://${template.absolutePath}",
            ),
        )
        val plan = EndpointPlan(stage, created["Id"] as String, created["StackId"] as String)
        val changes = review(plan)
        val details = if (changes.isEmpty()) "No changes" else "\n```json\n${prettyPrint(toJson(changes))}\n```"
        report("### coupling-endpoints-$stage\n\n`${plan.arn}`\n\n$details")
        return plan.takeIf { changes.isNotEmpty() }
    }

    private fun name(stage: String) = "endpoints-$run-$stage"

    private fun review(plan: EndpointPlan): List<*> {
        val (stage, arn, stackId) = plan
        require(stage in stages && stackId.startsWith("$prefix:stack/coupling-endpoints-$stage/"))
        require(arn.startsWith("$prefix:changeSet/${name(stage)}/"))
        val result = describe(plan)
        check(result["ChangeSetId"] == arn && result["StackId"] == stackId)
        val changes = result["Changes"] as List<*>
        if (result["Status"] == "FAILED" && result["StatusReason"] == unchanged && changes.isEmpty()) return changes
        check(result["Status"] == "CREATE_COMPLETE" && result["ExecutionStatus"] == "AVAILABLE" && changes.isNotEmpty()) {
            "$arn unavailable: ${result["StatusReason"] ?: result["ExecutionStatus"]}"
        }
        changes.forEach {
            val change = (it as Map<*, *>)["ResourceChange"] as Map<*, *>
            check(change["Action"] == "Modify" && change["Replacement"] == "False" && change["AfterContext"] != null) {
                "Unsafe or incomplete change in $arn: $change"
            }
        }
        return changes
    }

    private fun describe(plan: EndpointPlan): Map<*, *> {
        repeat(60) {
            val result = json(command(plan.stage, "describe-change-set", "--change-set-name", plan.arn, "--include-property-values"))
            if (result["Status"] !in listOf("CREATE_PENDING", "CREATE_IN_PROGRESS")) return result
            Thread.sleep(5000)
        }
        error("Timed out reviewing ${plan.arn}")
    }

    fun apply(plan: EndpointPlan) {
        check(review(plan).isNotEmpty())
        val stage = plan.stage
        val stack = (json(command(stage, "describe-stacks"))["Stacks"] as List<*>).single() as Map<*, *>
        check(stack["StackId"] == plan.stackId && stack["RoleARN"] == null) { "Unexpected stack or service role for $stage" }
        val before = resources(stage)
        command(stage, "execute-change-set", "--change-set-name", plan.arn)
        aws(listOf("cloudformation", "wait", "stack-update-complete", "--stack-name", plan.stackId))
        check(describe(plan)["ExecutionStatus"] == "EXECUTE_COMPLETE")
        check(resources(stage) == before) { "Physical IDs changed in $stage" }
        verifyEndpoints(directory.resolve("$stage.json"), before, aws)
        health(before.getValue("RestDomain"))
        report("### $stage verified\n\n`${plan.arn}`")
    }

    private fun resources(stage: String) = (json(command(stage, "list-stack-resources"))["StackResourceSummaries"] as List<*>)
        .map { it as Map<*, *> }
        .associate { it["LogicalResourceId"] as String to it["PhysicalResourceId"] as String }

    private fun command(stage: String, operation: String, vararg args: String) =
        aws(listOf("cloudformation", operation, "--stack-name", "coupling-endpoints-$stage", *args))
}
