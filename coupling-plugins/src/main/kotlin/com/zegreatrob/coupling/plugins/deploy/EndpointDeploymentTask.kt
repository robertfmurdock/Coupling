package com.zegreatrob.coupling.plugins.deploy

import groovy.json.JsonOutput.toJson
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

@DisableCachingByDefault(because = "Operates on live CloudFormation state")
abstract class EndpointDeploymentTask : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @get:Input
    abstract val preview: Property<Boolean>

    @get:Internal
    abstract val directory: DirectoryProperty

    @get:Internal
    abstract val backups: DirectoryProperty

    @TaskAction
    fun deploy() {
        val run = "${env("GITHUB_RUN_ID")}-${env("GITHUB_RUN_ATTEMPT")}"
        val summary = File(env("GITHUB_STEP_SUMMARY"))
        summary.appendText("## Endpoint updates at ${env("GITHUB_SHA")} ($run)\n\n")
        val deployment = EndpointDeployment(
            directory.get().asFile, run, ::aws,
            { summary.appendText("$it\n\n") },
            { stage, body ->
                val file = backups.file("$stage.json").get().asFile
                file.parentFile.mkdirs()
                file.writeText(body)
            },
            ::verifyHealth,
        )
        if (preview.get()) {
            val plans = deployment.preview()
            check(summary.length() < 1024 * 1024) { "Review exceeds GitHub summary limit" }
            File(env("GITHUB_OUTPUT")).appendText("plans=${toJson(plans)}\n")
        } else {
            val plan = EndpointPlan(env("ENDPOINT_STAGE"), env("ENDPOINT_ARN"), env("ENDPOINT_STACK_ID"))
            runCatching { deployment.apply(plan) }.onFailure {
                summary.appendText("### ${plan.stage} failed\n\n`${plan.arn}`\n\n${it.message}")
            }.getOrThrow()
        }
    }

    private fun env(key: String) = requireNotNull(System.getenv(key)?.takeIf(String::isNotBlank)) { "Missing $key" }

    private fun aws(args: List<String>): String {
        val output = ByteArrayOutputStream()
        execOperations.exec {
            commandLine(listOf("aws", "--region", "us-east-1", "--output", "json", "--no-cli-pager") + args)
            standardOutput = output
        }
        return output.toString(Charsets.UTF_8)
    }
}
