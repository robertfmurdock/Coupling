package com.zegreatrob.coupling.plugins.deploy

import groovy.json.JsonOutput.toJson
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class EndpointDeploymentTest {
    private val stages = listOf("sandbox", "prerelease", "prod")
    private val calls = mutableListOf<List<String>>()
    private val summaries = mutableListOf<String>()
    private var changed = stages
    private var replacement = "False"
    private var action = "Modify"
    private var execution = "AVAILABLE"
    private var reason = "The submitted information didn't contain changes. Submit different information to create a change set."
    private val directory = File("../deploy/endpoints")
    private val backups = mutableMapOf<String, String>()
    private val checked = mutableListOf<String>()
    private val deployment = EndpointDeployment(directory, "123-1", ::aws, summaries::add, backups::put, checked::add)
    private val applied = mutableSetOf<String>()
    private var drift = false
    private var role: String? = null

    @Test
    fun blocksExecutionWithAnUnexpectedStackRole() {
        val plan = deployment.preview().first()
        role = "arn:aws:iam::174159267544:role/other"
        assertFails { deployment.apply(plan) }
        assertTrue(calls.none { it[1] == "execute-change-set" })
    }

    @Test
    fun previewsEachStageWithItsOwnUpdateTemplate() {
        val plans = deployment.preview()
        assertEquals(stages, plans.map { it.stage })
        assertEquals(
            stages.map { "file://${File("../deploy/endpoints/$it.json").absolutePath}" },
            calls.filter { it[1] == "create-change-set" }.map {
                assertEquals("UPDATE", it.option("--change-set-type"))
                it.option("--template-body")
            },
        )
        assertEquals(stages.associateWith { directory.resolve("$it.json").readText() }, backups)
        assertEquals(
            mapOf("stage" to "sandbox", "arn" to plans.first().arn, "stackId" to plans.first().stackId),
            json(toJson(plans.first())),
        )
        assertTrue(summaries.all { "SecurityPolicy" in it })
        assertTrue(calls.none { it[1] == "execute-change-set" })
    }

    @Test
    fun excludesOnlyConfirmedEmptyUpdates() {
        changed = emptyList()
        assertEquals(emptyList(), deployment.preview())
        changed = listOf("prod")
        assertEquals(changed, deployment.preview().map { it.stage })
        reason = "Access denied"
        assertFails { deployment.preview() }
        assertEquals(9, summaries.size)
    }

    @Test
    fun blocksRemovalAndEvenConditionalReplacement() {
        changed = listOf("prerelease")
        action = "Remove"
        assertFails { deployment.preview() }
        action = "Modify"
        replacement = "Conditional"
        assertFails { deployment.preview() }
        assertEquals(6, summaries.size)
    }

    @Test
    fun refusesWrongTargetAndStaleReviewBeforeExecution() {
        val plan = deployment.preview().first()
        assertFails { deployment.apply(plan.copy(stage = "prod")) }
        assertFails { deployment.apply(plan.copy(arn = plan.arn + "other")) }
        execution = "OBSOLETE"
        assertFails { deployment.apply(plan) }
        assertTrue(calls.none { it[1] == "execute-change-set" })
    }

    @Test
    fun executionUsesOnlyReviewedArnsAndReportsIndependentResults() {
        val plans = deployment.preview()
        val outcomes = plans.map { runCatching { deployment.apply(it) }.isSuccess }
        assertEquals(listOf(true, false, true), outcomes)
        assertEquals(plans.map { it.arn }, calls.filter { it[1] == "execute-change-set" }.map { it.option("--change-set-name") })
        assertEquals(listOf("sandbox.coupling.zegreatrob.com", "coupling.zegreatrob.com"), checked)
        assertEquals(3, calls.count { it[1] == "create-change-set" })
    }

    @Test
    fun refusesToReportSuccessWhenTheRootMappingDiffers() {
        val plan = deployment.preview().first()
        drift = true
        assertTrue(assertFails { deployment.apply(plan) }.message.orEmpty().contains("RestRoot.RestApiId"))
        assertEquals(emptyList(), checked)
    }

    private fun domain(stage: String) = (if (stage == "prod") "" else "$stage.") + "coupling.zegreatrob.com"

    private fun resources(stage: String) = mapOf(
        "RestDomain" to domain(stage),
        "RestRoot" to "${domain(stage)}|",
        "SocketDomain" to "socket.${domain(stage)}",
        "SocketRoot" to "mapping-$stage",
        "SocketDistribution" to "distribution-$stage",
    )

    private fun readResource(args: List<String>): String {
        val identifier = args.option("--identifier")
        val stage = stages.first { identifier.contains("$it.") || identifier.endsWith("-$it") || it == "prod" }
        val template = directory.resolve("$stage.json").readText()
            .replace(Regex("""\{\s*"Ref": "(\w+)"\s*}""")) { toJson(resources(stage).getValue(it.groupValues[1])) }
        val definitions = json(template)["Resources"] as Map<*, *>
        val resource = definitions.values.map { it as Map<*, *> }.single { it["Type"] == args.option("--type-name") }
        val values = (resource["Properties"] as Map<*, *>).toMutableMap()
        values["ApiMappingKey"] = ""
        values["BasePath"] = ""
        if (drift && "RestApiId" in values) values["RestApiId"] = "wrong"
        return toJson(mapOf("ResourceDescription" to mapOf("Properties" to toJson(values))))
    }

    private fun List<String>.option(key: String) = get(indexOf(key) + 1)

    private fun aws(args: List<String>): String {
        calls.add(args)
        val stack = args.option("--stack-name")
        val stage = stack.removePrefix("coupling-endpoints-")
        val prefix = "arn:aws:cloudformation:us-east-1:174159267544"
        val id = "$prefix:stack/$stack/id"
        val arn = "$prefix:changeSet/endpoints-123-1-$stage/uuid"
        return when (args[1]) {
            "describe-stacks" -> toJson(mapOf("Stacks" to listOf(mapOf("StackId" to id, "RoleARN" to role))))
            "create-change-set" -> toJson(mapOf("Id" to arn, "StackId" to id))
            "describe-change-set" -> toJson(
                mapOf(
                    "StackId" to id, "ChangeSetId" to arn,
                    "Status" to if (stage in changed) "CREATE_COMPLETE" else "FAILED",
                    "ExecutionStatus" to if (stage in applied) "EXECUTE_COMPLETE" else execution, "StatusReason" to reason,
                    "Changes" to if (stage in changed) listOf(
                        mapOf(
                            "ResourceChange" to mapOf(
                                "Action" to action, "Replacement" to replacement,
                                "LogicalResourceId" to "RestDomain", "AfterContext" to "SecurityPolicy",
                            ),
                        ),
                    ) else emptyList<Any>(),
                ),
            )
            "get-template" -> toJson(mapOf("TemplateBody" to File("../deploy/endpoints/$stage.json").readText()))
            "list-stack-resources" -> toJson(
                mapOf(
                    "StackResourceSummaries" to resources(stage).map { (key, value) ->
                        mapOf("LogicalResourceId" to key, "PhysicalResourceId" to value)
                    },
                ),
            )
            "execute-change-set" -> {
                check(stage != "prerelease") { "Simulated failure" }
                applied.add(stage)
                ""
            }
            "wait" -> ""
            "get-resource" -> readResource(args)
            else -> error(args)
        }
    }
}
