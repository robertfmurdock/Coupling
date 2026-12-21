package com.zegreatrob.coupling.plugins.deploy

import groovy.json.JsonOutput.toJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class DashboardBootstrapTest {
    private val names = listOf("ze-great-team-dashboard-bootstrap", "ze-great-team-dashboard-github-bootstrap")
    private val calls = mutableListOf<List<String>>()
    private val completed = mutableSetOf<String>()
    private var failCore = false
    private var changeRole = false
    private var replaceBucket = false
    private var secretName = "ze-great-team-dashboard/current-pairs"
    private var addition: String? = null
    private var addedTo = names.first()
    private var physicalId = "arn:aws:secretsmanager:us-east-1:174159267544:secret:ze-great-team-dashboard/current-pairs-abc123"

    @Test
    fun coreMayProvisionTheDedicatedSecret() {
        addition = "CurrentPairsSecret"
        dashboard.apply(dashboard.preview(commands()))
        assertEquals(names.toSet(), completed)
    }

    @Test
    fun otherAdditionsStillStopPreview() {
        addition = "OtherSecret"
        assertFails { dashboard.preview(commands()) }
        addition = "CurrentPairsSecret"
        secretName = "unrelated"
        assertFails { dashboard.preview(commands()) }
        secretName = "ze-great-team-dashboard/current-pairs"
        addedTo = names.last()
        assertFails { dashboard.preview(commands()) }
    }

    @Test
    fun addingTheSecretDoesNotPermitBucketReplacement() {
        addition = "CurrentPairsSecret"
        replaceBucket = true
        val plans = dashboard.preview(commands())
        assertFails { dashboard.apply(plans) }
        assertEquals(setOf(names.first()), completed)
    }

    @Test
    fun wrongSecretStopsTheAdapterUpdate() {
        addition = "CurrentPairsSecret"
        physicalId = "unrelated"
        val plans = dashboard.preview(commands())
        assertFails { dashboard.apply(plans) }
        assertEquals(setOf(names.first()), completed)
    }

    @Test
    fun changedCoreRoleInvalidatesTheAdapterPreview() {
        changeRole = true
        val plans = dashboard.preview(commands())
        assertFails { dashboard.apply(plans) }
        assertEquals(setOf(names.first()), completed)
    }
    private val dashboard = DashboardBootstrap(StackUpdates("321-1", ::aws, {}, { _, _ -> })) {}

    @Test
    fun preservesPackageTemplatesAndParametersInCoreThenAdapterOrder() {
        val plans = dashboard.preview(commands())
        val previews = calls.filter { it[1] == "create-change-set" }
        assertEquals(names, previews.map { it.option("--stack-name") })
        assertEquals(listOf("file://core.yml", "file://github-oidc.yml"), previews.map { it.option("--template-body") })
        assertEquals(listOf("file://core.json", "file://github-oidc.json"), previews.map { it.option("--parameters") })
        dashboard.apply(plans)
        assertEquals(plans.map { it.arn }, calls.filter { it[1] == "execute-change-set" }.map { it.option("--change-set-name") })
    }

    @Test
    fun stopsBeforeAdapterOnCoreFailure() {
        failCore = true
        val plans = dashboard.preview(commands())
        assertFails { dashboard.apply(plans) }
        assertEquals(listOf(names.first()), calls.filter { it[1] == "execute-change-set" }.map { it.option("--stack-name") })
    }

    @Test
    fun rejectsUnexpectedHandoffOrReorderedApproval() {
        assertFails { dashboard.preview(commands().map { it.replace("UPDATE", "CREATE") }) }
        assertTrue(calls.isEmpty())
        val plans = dashboard.preview(commands())
        assertFails { dashboard.apply(plans.reversed()) }
        assertTrue(calls.none { it[1] == "execute-change-set" })
    }

    private fun commands() = listOf("core", "github-oidc").mapIndexed { index, kind ->
        toJson(
            mapOf(
                "kind" to kind,
                "awsCommand" to listOf(
                    "aws", "cloudformation", "create-change-set", "--stack-name", names[index],
                    "--change-set-name", "repair-$kind", "--change-set-type", "UPDATE",
                    "--template-body", "file://$kind.yml", "--parameters", "file://$kind.json",
                    "--capabilities", "CAPABILITY_NAMED_IAM", "--region", "us-east-1", "--no-cli-pager",
                ),
            ),
        )
    }

    private fun List<String>.option(key: String) = get(indexOf(key) + 1)

    private fun aws(args: List<String>): String {
        calls.add(args)
        if (args[1] == "wait") return ""
        val stack = args.option("--stack-name")
        val prefix = "arn:aws:cloudformation:us-east-1:174159267544"
        val id = "$prefix:stack/$stack/id"
        val arn = "$prefix:changeSet/${args.option("--change-set-name")}/uuid"
        return when (args[1]) {
            "get-template" -> toJson(mapOf("TemplateBody" to "previous"))

            "create-change-set" -> toJson(mapOf("Id" to arn, "StackId" to id))

            "describe-change-set" -> toJson(
                mapOf(
                    "StackId" to id,
                    "ChangeSetId" to args.option("--change-set-name"),
                    "Status" to "CREATE_COMPLETE",
                    "ExecutionStatus" to if (stack in completed) "EXECUTE_COMPLETE" else "AVAILABLE",
                    "Changes" to listOfNotNull(
                        addition?.takeIf { stack == addedTo }?.let {
                            mapOf(
                                "ResourceChange" to mapOf(
                                    "Action" to "Add",
                                    "LogicalResourceId" to it,
                                    "ResourceType" to "AWS::SecretsManager::Secret",
                                    "AfterContext" to """{"Properties":{"Name":"$secretName"}}""",
                                ),
                            )
                        },
                        mapOf("ResourceChange" to mapOf("Action" to "Modify", "Replacement" to "False", "AfterContext" to "policy")),
                    ),
                ),
            )

            "describe-stacks" -> {
                val outputs = listOf("CloudFormationExecutionRoleArn", "ApplicationStackName", "ArtifactBucketName").map { key ->
                    val changed = changeRole && stack in completed && key == "CloudFormationExecutionRoleArn"
                    mapOf("OutputKey" to key, "OutputValue" to if (changed) "new" else "old")
                }
                toJson(mapOf("Stacks" to listOf(mapOf("StackId" to id, "Outputs" to outputs))))
            }

            "list-stack-resources" -> {
                val added = addition?.takeIf { stack == addedTo && stack in completed }
                val bucket = if (replaceBucket && stack in completed) "new" else "old"
                val resources = listOfNotNull(
                    mapOf("LogicalResourceId" to "ArtifactBucket", "PhysicalResourceId" to bucket),
                    added?.let { mapOf("LogicalResourceId" to it, "PhysicalResourceId" to physicalId) },
                )
                toJson(mapOf("StackResourceSummaries" to resources))
            }

            "execute-change-set" -> {
                check(!failCore || stack != names.first())
                completed.add(stack)
                ""
            }

            else -> error(args)
        }
    }
}
