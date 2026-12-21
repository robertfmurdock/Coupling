package com.zegreatrob.coupling.plugins.deploy

private val stacks = mapOf(
    "core" to "ze-great-team-dashboard-bootstrap",
    "github-oidc" to "ze-great-team-dashboard-github-bootstrap",
)

internal class DashboardBootstrap(
    private val updates: StackUpdates,
    private val report: (String) -> Unit,
) {
    fun preview(commands: List<String>): List<StackPlan> {
        val handoffs = commands.map(::json)
        require(handoffs.map { it["kind"] } == stacks.keys.toList())
        val templates = handoffs.associate { handoff ->
            val kind = handoff["kind"] as String
            kind to templateArguments(handoff["awsCommand"] as List<*>, stacks.getValue(kind))
        }
        return stacks.mapNotNull { (kind, stack) -> updates.preview(kind, stack, templates.getValue(kind)) }
    }

    private fun templateArguments(command: List<*>, stack: String): List<String> {
        require(command.take(5) == listOf("aws", "cloudformation", "create-change-set", "--stack-name", stack))
        require(command[5] == "--change-set-name" && command.slice(7..8) == listOf("--change-set-type", "UPDATE"))
        require(command[9] == "--template-body" && command[11] == "--parameters")
        require(command.drop(13) == listOf("--capabilities", "CAPABILITY_NAMED_IAM", "--region", "us-east-1", "--no-cli-pager"))
        require(listOf(10, 12).all { (command[it] as String).startsWith("file://") })
        return command.slice(9..14).map { it as String }
    }

    fun apply(plans: List<StackPlan>) {
        val kinds = plans.map { it.stage }
        require(kinds.isNotEmpty() && kinds == stacks.keys.filter { it in kinds })
        plans.forEach { plan ->
            val stack = stacks.getValue(plan.stage)
            runCatching {
                val before = if (plan.stage == "core") adapterInputs() else null
                updates.apply(plan, stack)
                if (before != null) check(adapterInputs() == before) { "Core outputs changed. Review a fresh preview." }
            }.onFailure { report("### $stack failed\n\n`${plan.arn}`\n\n${it.message}") }.getOrThrow()
            report("### $stack updated\n\n`${plan.arn}`")
        }
    }

    private fun adapterInputs(): List<String> {
        val outputs = updates.outputs(stacks.getValue("core"))
        return listOf("CloudFormationExecutionRoleArn", "ApplicationStackName", "ArtifactBucketName").map(outputs::getValue)
    }
}
