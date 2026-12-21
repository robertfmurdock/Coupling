package com.zegreatrob.coupling.plugins.deploy

import groovy.json.JsonOutput.toJson
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

abstract class StackUpdateTask : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @get:Internal
    abstract val backups: DirectoryProperty

    protected fun runId() = "${env("GITHUB_RUN_ID")}-${env("GITHUB_RUN_ATTEMPT")}"

    protected fun report(message: String) = File(env("GITHUB_STEP_SUMMARY")).appendText("$message\n\n")

    protected fun backup(stage: String, body: String) {
        val file = backups.file("$stage.${if (stage in listOf("core", "github-oidc")) "yaml" else "json"}").get().asFile
        file.parentFile.mkdirs()
        file.writeText(body)
    }

    internal fun writePlans(plans: List<StackPlan>) {
        check(File(env("GITHUB_STEP_SUMMARY")).length() < 1024 * 1024) { "Review exceeds GitHub summary limit" }
        File(env("GITHUB_OUTPUT")).appendText("plans=${toJson(plans)}\n")
    }

    protected fun env(key: String) = requireNotNull(System.getenv(key)?.takeIf(String::isNotBlank)) { "Missing $key" }

    protected fun aws(args: List<String>): String {
        val output = ByteArrayOutputStream()
        execOperations.exec {
            commandLine(listOf("aws", "--region", "us-east-1", "--output", "json", "--no-cli-pager") + args)
            standardOutput = output
        }
        return output.toString(Charsets.UTF_8)
    }
}

@DisableCachingByDefault(because = "Operates on live CloudFormation state")
abstract class EndpointDeploymentTask : StackUpdateTask() {
    @get:Input
    abstract val preview: Property<Boolean>

    @get:Internal
    abstract val directory: DirectoryProperty

    @TaskAction
    fun deploy() {
        report("## Endpoint updates at ${env("GITHUB_SHA")} (${runId()})")
        val deployment = EndpointDeployment(directory.get().asFile, runId(), ::aws, ::report, ::backup, ::verifyHealth)
        if (preview.get()) {
            writePlans(deployment.preview())
        } else {
            val plan = StackPlan(env("ENDPOINT_STAGE"), env("ENDPOINT_ARN"), env("ENDPOINT_STACK_ID"))
            runCatching { deployment.apply(plan) }.onFailure {
                report("### ${plan.stage} failed\n\n`${plan.arn}`\n\n${it.message}")
            }.getOrThrow()
        }
    }
}

@DisableCachingByDefault(because = "Creates live dashboard change sets")
abstract class PreviewDashboardBootstrapTask : StackUpdateTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val core: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val adapter: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @TaskAction
    fun preview() {
        report("## Dashboard bootstrap at ${env("GITHUB_SHA")} (${runId()})")
        val desired = json(manifest.get().asFile.readText())["desiredState"] as Map<*, *>
        val templates = desired["templates"] as Map<*, *>
        val commands = listOf(core, adapter).map { it.get().asFile.readText() }
        listOf("core", "githubOidc").zip(commands).forEach { (kind, command) ->
            val handoff = json(command)
            val expected = templates[kind] as Map<*, *>
            check(listOf("contractVersion", "templateRevision").all { handoff[it] == expected[it] }) {
                "Review the installed $kind template and update bootstrap.json before previewing"
            }
        }
        writePlans(DashboardBootstrap(StackUpdates(runId(), ::aws, ::report, ::backup), ::report).preview(commands))
    }
}

@DisableCachingByDefault(because = "Updates live dashboard bootstrap stacks")
abstract class ApplyDashboardBootstrapTask : StackUpdateTask() {
    @TaskAction
    fun applyReviewed() {
        val plans = (JsonSlurper().parseText(env("BOOTSTRAP_PLANS")) as List<*>).map {
            val plan = it as Map<*, *>
            StackPlan(plan["stage"] as String, plan["arn"] as String, plan["stackId"] as String)
        }
        report("## Dashboard bootstrap execution at ${env("GITHUB_SHA")}")
        DashboardBootstrap(StackUpdates(runId(), ::aws, ::report, ::backup), ::report).apply(plans)
    }
}
