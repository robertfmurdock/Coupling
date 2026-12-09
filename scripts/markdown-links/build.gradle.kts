import com.zegreatrob.coupling.plugins.docs.CheckMarkdownLinks
import com.zegreatrob.coupling.plugins.js.nodeModulesDir
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin

plugins {
    id("com.zegreatrob.coupling.plugins.jstools")
}

kotlin {
    js {
        nodejs()
    }
}

dependencies {
    jsMainImplementation(npmConstrained("remark-cli"))
    jsMainImplementation(npmConstrained("remark-validate-links"))
}

tasks {
    val checkMarkdownLinks = register<CheckMarkdownLinks>("checkMarkdownLinks") {
        dependsOn(":kotlinNpmInstall")
        repositoryRoot.set(rootProject.layout.projectDirectory)
        nodeExecutable.set(NodeJsPlugin.apply(rootProject).executable)
        nodeModules.set(project.nodeModulesDir)
    }
    named("check") {
        dependsOn(checkMarkdownLinks)
    }
}
