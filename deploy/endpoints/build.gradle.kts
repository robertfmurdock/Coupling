import com.zegreatrob.coupling.plugins.deploy.EndpointDeploymentTask

tasks.register<EndpointDeploymentTask>("previewEndpoints") {
    group = "deployment"
    description = "Reviews UPDATE change sets for every public endpoint stack."
    preview.set(true)
}

tasks.register<EndpointDeploymentTask>("applyEndpoints") {
    group = "deployment"
    description = "Executes one reviewed endpoint change set and verifies its resources."
    preview.set(false)
}

tasks.withType<EndpointDeploymentTask>().configureEach {
    directory.set(layout.projectDirectory)
    backups.set(layout.buildDirectory.dir("previous"))
}
