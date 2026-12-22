import com.zegreatrob.coupling.plugins.deploy.ApplyDashboardBootstrapTask
import com.zegreatrob.coupling.plugins.deploy.PreviewDashboardBootstrapTask
import com.zegreatrob.coupling.plugins.js.npmConstrained
import com.zegreatrob.coupling.plugins.dashboard.DashboardApplicationParametersTask
import com.zegreatrob.coupling.plugins.dashboard.setup
import com.zegreatrob.coupling.plugins.js.NodeExec
import com.zegreatrob.coupling.plugins.js.setup
import com.zegreatrob.coupling.plugins.dashboard.DashboardHandoffCommandTask
import com.zegreatrob.coupling.plugins.dashboard.DashboardEndpointHealthTask
import groovy.json.JsonSlurper
import org.gradle.api.tasks.Exec

plugins {
    id("com.zegreatrob.coupling.plugins.jstools")
}

kotlin {
    js {
        nodejs()
    }
}

kotlin.sourceSets.jsMain {
    dependencies {
        npmConstrained("@continuous-excellence/ze-great-dashboard-aws")
        npmConstrained("yaml")
    }
}

val dashboardRegion = "us-east-1"
val dashboardStackName = "ze-great-team-dashboard"
val boardConfig = layout.projectDirectory.file("board.yaml")
val dashboardBootstrapManifest = layout.projectDirectory.file("bootstrap.json")
val dashboardParametersFile = layout.buildDirectory.file("dashboard/application-parameters.json")
val releaseDirectory = layout.buildDirectory.dir("release")
val dashboardDryRun = providers.gradleProperty("dashboardDryRun").map(String::toBoolean).orElse(false)
val dashboardExecutionRoleArn = providers.environmentVariable("AWS_CLOUDFORMATION_EXECUTION_ROLE_ARN")
val dashboardCredentialsParameterArnDefault = "arn:aws:ssm:us-east-1:174159267544:parameter/ze-great-team-dashboard/github-credentials"
val dashboardCredentialsParameterArn = providers
    .environmentVariable("DASHBOARD_GITHUB_CREDENTIALS_PARAMETER_ARN")
    .orElse(dashboardCredentialsParameterArnDefault)
val bootstrapWorkDirectory = layout.projectDirectory.dir("build/bootstrap")
val coreDeployedStackFile = bootstrapWorkDirectory.file("core-deployed-stack.json")
val githubOidcDeployedStackFile = bootstrapWorkDirectory.file("github-oidc-deployed-stack.json")
val coreBootstrapParametersFile = bootstrapWorkDirectory.file("core-bootstrap-parameters.json")
val githubOidcBootstrapParametersFile = bootstrapWorkDirectory.file("github-oidc-bootstrap-parameters.json")
val coreChangeSetCommandFile = bootstrapWorkDirectory.file("core-change-set-command.json")
val githubOidcChangeSetCommandFile = bootstrapWorkDirectory.file("github-oidc-change-set-command.json")

tasks {
    val dashboardApplicationParameters = register<DashboardApplicationParametersTask>("dashboardApplicationParameters") {
        group = "deployment"
        description = "Generates dashboard application parameters from the consumer bootstrap manifest."
        setup(project)
        bootstrapConfig.set(dashboardBootstrapManifest)
        parametersFile.set(dashboardParametersFile)
        credentialsParameterArn.set(dashboardCredentialsParameterArn)
        // All authenticated viewers on the existing Auth0 audience. Review changes independently of board.yaml.
        approvedViewerPolicy.set("v1:sha256:3175d6def4550e5f1724702a7ed160bf2303f8f04a58452bfc22f6ccab27e35a")
        dependsOn(":kotlinNpmInstall")
    }
    val captureGithubOidcBootstrapStack = register<Exec>("captureGithubOidcBootstrapStack") {
        group = "deployment"
        description = "Captures the deployed GitHub OIDC dashboard bootstrap stack as JSON."
        commandLine(
            "aws", "cloudformation", "describe-stacks",
            "--stack-name", "ze-great-team-dashboard-github-bootstrap",
            "--region", dashboardRegion,
            "--output", "json", "--no-cli-pager",
        )
        outputs.file(githubOidcDeployedStackFile)
        outputs.upToDateWhen { false }
        doFirst {
            val output = outputs.files.singleFile
            output.parentFile.mkdirs()
            standardOutput = output.outputStream()
        }
    }
    val releaseScript = layout.projectDirectory.file("release.cjs")
    val selection = providers.environmentVariable("CURRENT_PAIRS_RELEASE")
    val selectedBoard = layout.buildDirectory.file("dashboard/board.yaml")
    val prepareBoard = register<NodeExec>("prepareDashboardBoard") {
        group = "deployment"
        description = "Verifies the promoted Current Pairs release when the deployed administrator policy opts in."
        setup(project)
        dependsOn(":kotlinNpmInstall")
        inputs.files(releaseScript, boardConfig, captureGithubOidcBootstrapStack)
        outputs.file(selectedBoard)
        outputs.upToDateWhen { false }
        arguments.addAll(releaseScript.asFile.absolutePath, boardConfig.asFile.absolutePath)
        arguments.add(selectedBoard.map { it.asFile.absolutePath })
        arguments.add(githubOidcDeployedStackFile.asFile.absolutePath)
        arguments.add(selection)
    }
    val packageBoard = if (selection.isPresent) {
        layout.file(prepareBoard.map { it.outputs.files.singleFile })
    } else {
        providers.provider { boardConfig }
    }
    val dashboardPackage = register<NodeExec>("dashboardPackage") {
        group = "deployment"
        description = "Packages the Ze Great Team dashboard Lambda release."
        setup(project)
        nodeCommand.set("ze-great-dashboard-aws")
        environment("ENABLE_PRERELEASE_FEATURES", "true")
        arguments.addAll("package", "--board-config")
        arguments.add(packageBoard.map { it.asFile.absolutePath })
        arguments.addAll(dashboardParametersFile.zip(releaseDirectory) { parameters, release -> listOf(
            "--parameters", parameters.asFile.absolutePath,
            "--output", release.asFile.absolutePath,
        ) })
        inputs.files(packageBoard, dashboardParametersFile)
        outputs.dir(releaseDirectory)
        dependsOn(dashboardApplicationParameters)
    }
    val grant = layout.projectDirectory.file("current-pairs-grant.json")
    val composeScript = layout.projectDirectory.file("compose.cjs")
    val composedDirectory = layout.buildDirectory.dir("composed")
    val testDashboardComposition = register<NodeExec>("testDashboardComposition") {
        group = "verification"
        description = "Checks Current Pairs grants against the packaged Dashboard template."
        setup(project)
        val testScript = layout.projectDirectory.file("compose.test.cjs")
        arguments.set(releaseDirectory.map { listOf(testScript.asFile.absolutePath, it.asFile.absolutePath) })
        val core = projectNodeModulesDir.file("@continuous-excellence/ze-great-dashboard-aws/bootstrap/core-v1.yml")
        val adapter = projectNodeModulesDir.file("@continuous-excellence/ze-great-dashboard-aws/bootstrap/github-oidc-v2.yml")
        inputs.file(rootProject.layout.projectDirectory.file("client/widget/security.txt"))
        inputs.files(testScript, releaseScript, composeScript, layout.projectDirectory.file("bootstrap.cjs"), grant, core, adapter, boardConfig, dashboardPackage)
        arguments.add(core.map { it.asFile.absolutePath })
        arguments.add(adapter.map { it.asFile.absolutePath })
    }
    named("check") {
        dependsOn(testDashboardComposition)
    }

    val dashboardDoctor = register<NodeExec>("dashboardDoctor") {
        group = "verification"
        description = "Checks dashboard deployment prerequisites without modifying AWS."
        setup(project)
        nodeCommand.set("ze-great-dashboard-aws")
        arguments.set(dashboardParametersFile.map { parameters ->
            listOf("doctor", "--parameters", parameters.asFile.absolutePath, "--region", dashboardRegion)
        })
        inputs.file(dashboardParametersFile)
        dependsOn(dashboardApplicationParameters)
    }

    val dashboardBootstrapCheck = register<NodeExec>("dashboardBootstrapCheck") {
        group = "verification"
        description = "Checks the deployed dashboard bootstrap contracts without modifying AWS."
        setup(project)
        nodeCommand.set("ze-great-dashboard-aws")
        arguments.set(listOf(
            "bootstrap", "check",
            "--config", dashboardBootstrapManifest.asFile.absolutePath,
        ))
        inputs.file(dashboardBootstrapManifest)
        dependsOn(":kotlinNpmInstall")
    }

    val captureCoreBootstrapStack = register<Exec>("captureCoreBootstrapStack") {
        group = "deployment"
        description = "Captures the deployed core dashboard bootstrap stack as JSON."
        commandLine(
            "aws", "cloudformation", "describe-stacks",
            "--stack-name", "ze-great-team-dashboard-bootstrap",
            "--region", dashboardRegion,
            "--output", "json", "--no-cli-pager",
        )
        outputs.file(coreDeployedStackFile)
        outputs.upToDateWhen { false }
        doFirst {
            val output = outputs.files.singleFile
            output.parentFile.mkdirs()
            standardOutput = output.outputStream()
        }
    }
    val composeDashboard = register<NodeExec>("composeDashboard") {
        group = "deployment"
        description = "Validates the operator grant and prepares the Dashboard deployment template."
        setup(project)
        arguments.set(releaseDirectory.zip(composedDirectory) { release, output ->
            listOf(composeScript.asFile.absolutePath, release.asFile.absolutePath, output.asFile.absolutePath)
        })
        inputs.files(composeScript, releaseScript, packageBoard, dashboardPackage)
        inputs.files(captureCoreBootstrapStack, captureGithubOidcBootstrapStack)
        arguments.addAll(coreDeployedStackFile.asFile.absolutePath, githubOidcDeployedStackFile.asFile.absolutePath)
        arguments.add(packageBoard.map { it.asFile.absolutePath })
        arguments.add(selection.orElse(""))
        // Rotation changes the current secret version without changing the stack outputs.
        outputs.upToDateWhen { false }
        outputs.dir(composedDirectory)
    }
    val preserveCoreBootstrapParameters = register<NodeExec>("preserveCoreBootstrapParameters") {
        group = "deployment"
        description = "Preserves deployed core bootstrap parameters for administrator review."
        setup(project)
        nodeCommand.set("ze-great-dashboard-aws")
        arguments.set(listOf(
            "bootstrap", "parameters", "--kind", "core",
            "--config", dashboardBootstrapManifest.asFile.absolutePath,
            "--deployed-stack-json", coreDeployedStackFile.asFile.absolutePath,
            "--output", coreBootstrapParametersFile.asFile.absolutePath,
        ))
        inputs.file(dashboardBootstrapManifest)
        inputs.file(coreDeployedStackFile)
        outputs.file(coreBootstrapParametersFile)
        dependsOn(captureCoreBootstrapStack)
        dependsOn(":kotlinNpmInstall")
    }
    val preserveGithubOidcBootstrapParameters = register<NodeExec>("preserveGithubOidcBootstrapParameters") {
        group = "deployment"
        description = "Preserves deployed GitHub OIDC bootstrap parameters for administrator review."
        setup(project)
        nodeCommand.set("ze-great-dashboard-aws")
        arguments.set(listOf(
            "bootstrap", "parameters", "--kind", "github-oidc",
            "--config", dashboardBootstrapManifest.asFile.absolutePath,
            "--deployed-stack-json", githubOidcDeployedStackFile.asFile.absolutePath,
            "--core-stack-json", coreDeployedStackFile.asFile.absolutePath,
            "--output", githubOidcBootstrapParametersFile.asFile.absolutePath,
        ))
        inputs.files(dashboardBootstrapManifest, githubOidcDeployedStackFile, coreDeployedStackFile)
        outputs.file(githubOidcBootstrapParametersFile)
        dependsOn(captureGithubOidcBootstrapStack, captureCoreBootstrapStack)
        dependsOn(":kotlinNpmInstall")
    }
    fun bootstrapCommand(
        kind: String,
        taskSuffix: String,
        stack: String,
        parameters: RegularFile,
        preserve: TaskProvider<NodeExec>,
        handoff: RegularFile,
    ): TaskProvider<NodeExec> {
        val command = bootstrapWorkDirectory.file("vendor-$kind-command.json")
        val vendor = register<NodeExec>("vendor${taskSuffix}Command") {
            group = "deployment"
            description = "Generates the packaged Dashboard $kind handoff."
            setup(project)
            nodeCommand.set("ze-great-dashboard-aws")
            arguments.set(listOf(
                "bootstrap", "change-set", "--kind", kind,
                "--config", dashboardBootstrapManifest.asFile.absolutePath,
                "--stack-name", stack,
                "--change-set-name", "repair-$kind", "--change-set-type", "UPDATE",
                "--parameters", parameters.asFile.absolutePath,
            ))
            inputs.files(dashboardBootstrapManifest, preserve)
            outputFile.set(command)
            outputs.upToDateWhen { false }
            doFirst { outputs.files.singleFile.parentFile.mkdirs() }
            dependsOn(":kotlinNpmInstall")
        }
        return register<NodeExec>("generate${taskSuffix}BootstrapUpdateChangeSet") {
            group = "deployment"
            description = "Prepares the $kind bootstrap UPDATE command for administrator review."
            val couplingFilePrefix = "file://${rootProject.layout.projectDirectory.asFile.absolutePath}/"
            setup(project)
            val script = layout.projectDirectory.file("bootstrap.cjs")
            val template = bootstrapWorkDirectory.file("$kind.yml")
            arguments.set(listOf(script.asFile.absolutePath, command.asFile.absolutePath, template.asFile.absolutePath, kind))
            inputs.files(script, vendor)
            if (kind == "github-oidc") inputs.file(grant)
            outputs.file(template)
            outputFile.set(handoff)
            outputs.upToDateWhen { false }
            doLast {
                val response = JsonSlurper().parse(outputFile.get().asFile) as Map<*, *>
                val awsCommand = response["awsCommand"] as List<*>
                logger.lifecycle("CloudShell command ($kind change set):")
                logger.lifecycle(awsCommand.joinToString(" ") {
                    val argument = it.toString().replaceFirst(couplingFilePrefix, "file://")
                    "'${argument.replace("'", "'\\''")}'"
                })
                logger.lifecycle("After review, dispatch and wait ($kind):")
                logger.lifecycle(
                    "aws cloudformation execute-change-set --change-set-name repair-$kind --stack-name " +
                        "$stack --region us-east-1 --no-cli-pager && " +
                        "aws cloudformation wait stack-update-complete --stack-name $stack --region us-east-1",
                )
            }
        }
    }
    val generateCoreBootstrapUpdateChangeSet = bootstrapCommand(
        "core", "Core", "ze-great-team-dashboard-bootstrap",
        coreBootstrapParametersFile, preserveCoreBootstrapParameters, coreChangeSetCommandFile,
    )
    val generateGithubOidcBootstrapUpdateChangeSet = bootstrapCommand(
        "github-oidc", "GithubOidc", "ze-great-team-dashboard-github-bootstrap",
        githubOidcBootstrapParametersFile, preserveGithubOidcBootstrapParameters, githubOidcChangeSetCommandFile,
    )
    val dashboardBootstrapUpgrade = register<NodeExec>("dashboardBootstrapUpgrade") {
        group = "deployment"
        description = "Updates the desired-state bootstrap metadata; review and commit the manifest mutation."
        setup(project)
        nodeCommand.set("ze-great-dashboard-aws")
        arguments.set(listOf(
            "bootstrap", "upgrade", "--config", dashboardBootstrapManifest.asFile.absolutePath,
        ))
        inputs.file(dashboardBootstrapManifest)
        outputs.file(dashboardBootstrapManifest)
        outputs.upToDateWhen { false }
        dependsOn(":kotlinNpmInstall")
    }
    register("dashboardBootstrapGenerateChangeSets") {
        group = "deployment"
        description = "Captures bootstrap stacks, preserves parameters, and generates both UPDATE change sets for review."
        dependsOn(generateCoreBootstrapUpdateChangeSet, generateGithubOidcBootstrapUpdateChangeSet)
    }
    register<PreviewDashboardBootstrapTask>("previewDashboardBootstrap") {
        group = "deployment"
        description = "Previews both existing dashboard bootstrap stacks using preserved parameters."
        core.set(generateCoreBootstrapUpdateChangeSet.flatMap { it.outputFile })
        adapter.set(generateGithubOidcBootstrapUpdateChangeSet.flatMap { it.outputFile })
        manifest.set(dashboardBootstrapManifest)
        backups.set(layout.buildDirectory.dir("previous"))
    }
    val applyDashboardBootstrap = register<ApplyDashboardBootstrapTask>("applyDashboardBootstrap") {
        group = "deployment"
        description = "Applies the approved core and GitHub OIDC change sets in dependency order."
    }
    dashboardBootstrapCheck.configure {
        mustRunAfter(applyDashboardBootstrap)
    }
    register("dashboardBootstrapRevalidate") {
        group = "verification"
        description = "Revalidates dashboard bootstrap contracts after administrator changes."
        dependsOn(dashboardBootstrapCheck)
    }
    val composedHandoff = layout.file(composeDashboard.map { it.outputs.files.singleFile.resolve("deployment.json") })
    val dashboardUploadArtifact = register<DashboardHandoffCommandTask>("dashboardUploadArtifact") {
        group = "deployment"
        description = "Executes the generated dashboard artifact upload handoff."
        deploymentFile.set(composedHandoff)
        commandName.set("upload")
        runtimeValues.put("AWS_REGION", dashboardRegion)
        dryRun.set(dashboardDryRun)
    }
    val dashboardDeployStack = register<DashboardHandoffCommandTask>("dashboardDeployStack") {
        group = "deployment"
        description = "Executes the generated dashboard CloudFormation handoff, or validates its template with -PdashboardDryRun=true."
        deploymentFile.set(composedHandoff)
        commandName.set("deploy")
        runtimeValues.put("AWS_REGION", dashboardRegion)
        runtimeValues.put("STACK_NAME", dashboardStackName)
        runtimeValues.put("AWS_CLOUDFORMATION_EXECUTION_ROLE_ARN", dashboardExecutionRoleArn)
        dryRun.set(dashboardDryRun)
        dependsOn(dashboardBootstrapCheck, dashboardDoctor, dashboardUploadArtifact)
    }
    val dashboardGatewayHealthCheck = register<DashboardEndpointHealthTask>("dashboardGatewayHealthCheck") {
        group = "verification"
        description = "Verifies the deployed immutable Lambda artifact and waits for health through the public gateway."
        bootstrapManifest.set(dashboardBootstrapManifest)
        region.set(dashboardRegion)
        releaseParameters.set(releaseDirectory.map { it.file("parameters.json") })
        applicationStackName.set(dashboardStackName)
        endpointFile.set(layout.buildDirectory.file("release/gateway-url.txt"))
        dryRun.set(dashboardDryRun)
        dependsOn(dashboardDeployStack)
    }
    register("dashboardDeploy") {
        group = "deployment"
        description = "Deploys the dashboard application and verifies it through the existing public gateway."
        dependsOn(dashboardGatewayHealthCheck)
    }
}
