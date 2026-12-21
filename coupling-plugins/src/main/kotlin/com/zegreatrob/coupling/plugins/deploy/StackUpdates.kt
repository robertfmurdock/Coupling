package com.zegreatrob.coupling.plugins.deploy

import groovy.json.JsonOutput.prettyPrint
import groovy.json.JsonOutput.toJson
import groovy.json.JsonSlurper

internal data class StackPlan(val stage: String, val arn: String, val stackId: String)

private const val PREFIX = "arn:aws:cloudformation:us-east-1:174159267544"
private const val SECRET_ID = "CurrentPairsSecret"
private const val SECRET_NAME = "ze-great-team-dashboard/current-pairs"
private val secretArn = Regex("arn:aws:secretsmanager:us-east-1:174159267544:secret:$SECRET_NAME-[a-zA-Z0-9]{6}")
private const val UNCHANGED = "The submitted information didn't contain changes. Submit different information to create a change set."
internal fun json(text: String) = JsonSlurper().parseText(text) as Map<*, *>

internal class StackUpdates(
    private val run: String,
    private val aws: (List<String>) -> String,
    private val report: (String) -> Unit,
    private val backup: (String, String) -> Unit,
) {
    fun preview(stage: String, stack: String, template: List<String>): StackPlan? {
        val previous = requireNotNull(json(command(stack, "get-template"))["TemplateBody"])
        backup(stage, if (previous is String) previous else prettyPrint(toJson(previous)))
        val created = json(
            command(
                stack,
                "create-change-set",
                "--change-set-name",
                name(stage, stack),
                "--change-set-type",
                "UPDATE",
                *template.toTypedArray(),
            ),
        )
        val plan = StackPlan(stage, created["Id"] as String, created["StackId"] as String)
        val changes = review(plan, stack)
        val details = if (changes.isEmpty()) "No changes" else "\n```json\n${prettyPrint(toJson(changes))}\n```"
        report("### $stack\n\n`${plan.arn}`\n\n$details")
        return plan.takeIf { changes.isNotEmpty() }
    }

    private fun name(stage: String, stack: String) = if (stack.startsWith("coupling-endpoints-")) "endpoints-$run-$stage" else "bootstrap-$run-$stage"

    private fun review(plan: StackPlan, stack: String): List<*> {
        val (stage, arn, stackId) = plan
        require(stackId.startsWith("$PREFIX:stack/$stack/"))
        require(arn.startsWith("$PREFIX:changeSet/${name(stage, stack)}/"))
        val result = describe(plan, stack)
        check(result["ChangeSetId"] == arn && result["StackId"] == stackId)
        val changes = result["Changes"] as List<*>
        if (result["Status"] == "FAILED" && result["StatusReason"] == UNCHANGED && changes.isEmpty()) return changes
        check(result["Status"] == "CREATE_COMPLETE" && result["ExecutionStatus"] == "AVAILABLE" && changes.isNotEmpty()) {
            "$arn unavailable: ${result["StatusReason"] ?: result["ExecutionStatus"]}"
        }
        changes.forEach {
            val change = (it as Map<*, *>)["ResourceChange"] as Map<*, *>
            val modification = change["Action"] == "Modify" && change["Replacement"] == "False"
            check(change["AfterContext"] != null && (modification || addsCurrentPairsSecret(stack, change))) {
                "Unsafe or incomplete change in $arn: $change"
            }
        }
        return changes
    }

    private fun addsCurrentPairsSecret(stack: String, change: Map<*, *>): Boolean {
        if (stack != "ze-great-team-dashboard-bootstrap" || change["Action"] != "Add") return false
        if (change["LogicalResourceId"] != SECRET_ID || change["ResourceType"] != "AWS::SecretsManager::Secret") return false
        val properties = json(change["AfterContext"] as String)["Properties"] as? Map<*, *>
        return properties == mapOf("Name" to SECRET_NAME)
    }

    private fun describe(plan: StackPlan, stack: String): Map<*, *> {
        repeat(60) {
            val result = json(command(stack, "describe-change-set", "--change-set-name", plan.arn, "--include-property-values"))
            if (result["Status"] !in listOf("CREATE_PENDING", "CREATE_IN_PROGRESS")) return result
            Thread.sleep(5000)
        }
        error("Timed out reviewing ${plan.arn}")
    }

    private fun describeStack(stack: String) = (json(command(stack, "describe-stacks"))["Stacks"] as List<*>).single() as Map<*, *>

    fun outputs(stack: String) = (describeStack(stack)["Outputs"] as List<*>)
        .map { it as Map<*, *> }
        .associate { it["OutputKey"] as String to it["OutputValue"] as String }

    fun apply(plan: StackPlan, stack: String): Map<String, String> {
        val changes = review(plan, stack)
        check(changes.isNotEmpty())
        val addingSecret = changes.any { ((it as Map<*, *>)["ResourceChange"] as Map<*, *>)["Action"] == "Add" }
        val stage = plan.stage
        val current = describeStack(stack)
        check(current["StackId"] == plan.stackId && current["RoleARN"] == null) { "Unexpected stack or service role for $stage" }
        val before = resources(stack)
        if (addingSecret) check(SECRET_ID !in before)
        command(stack, "execute-change-set", "--change-set-name", plan.arn)
        aws(listOf("cloudformation", "wait", "stack-update-complete", "--stack-name", plan.stackId))
        check(describe(plan, stack)["ExecutionStatus"] == "EXECUTE_COMPLETE")
        val after = resources(stack)
        if (addingSecret) check(secretArn.matches(after.getValue(SECRET_ID)))
        val existing = if (addingSecret) after - SECRET_ID else after
        check(existing == before) { "Physical IDs changed in $stage" }
        return before
    }

    private fun resources(stack: String) = (json(command(stack, "list-stack-resources"))["StackResourceSummaries"] as List<*>)
        .map { it as Map<*, *> }
        .associate { it["LogicalResourceId"] as String to it["PhysicalResourceId"] as String }

    private fun command(stack: String, operation: String, vararg args: String) = aws(listOf("cloudformation", operation, "--stack-name", stack, *args))
}
