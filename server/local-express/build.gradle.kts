import com.zegreatrob.coupling.plugins.js.npmConstrained
import com.zegreatrob.coupling.plugins.js.CacheableNodeExec
import com.zegreatrob.coupling.plugins.js.setup
import com.zegreatrob.coupling.plugins.util.localStackRuntimeAttribute
import org.jetbrains.kotlin.gradle.targets.js.npm.npmProject

plugins {
    id("com.zegreatrob.coupling.plugins.jstools")
}

val bundleName = "coupling-local-express"
kotlin {
    js {
        outputModuleName = bundleName
        nodejs()
    }
    sourceSets {
        all { languageSettings.optIn("kotlin.js.ExperimentalWasmJsInterop") }
    }
}

kotlin.sourceSets.jsMain {
    dependencies {
        npmConstrained("ws")
    }
}

dependencies {
    jsMainImplementation("org.jetbrains.kotlin-wrappers:kotlin-node")
}

val localStackRuntime = configurations.create("localStackRuntime") {
    isCanBeConsumed = true
    isCanBeResolved = false
    attributes.attribute(localStackRuntimeAttribute, "directory")
}

val bundleDirectory = layout.buildDirectory.dir("adapter")
val npmProject = kotlin.js().compilations.named("main").map { it.npmProject }
val bundleAdapter = tasks.register<CacheableNodeExec>("bundleAdapter") {
    val executable = tasks.named("jsProductionExecutableCompileSync")
    val config = layout.projectDirectory.file("webpack.config.cjs")
    dependsOn(":kotlinNpmInstall")
    mustRunAfter(":kotlinStoreYarnLock")
    inputs.files(executable.map { it.outputs.files })
    inputs.file(config)
    inputs.file(npmProject.map { it.packageJsonFile })
    inputs.file(rootProject.layout.projectDirectory.file("kotlin-js-store/yarn.lock"))
    outputs.dir(bundleDirectory)

    setup(project)
    nodeModulesDir.set(npmProject.flatMap { it.nodeModulesDir })
    npmProjectDir.set(npmProject.flatMap { it.dir })
    taskWorkingDirectory.set(npmProject.flatMap { it.dir })
    nodeCommand.set("webpack")
    arguments.set(bundleDirectory.map {
        listOf("--config", config.asFile.absolutePath, "--entry", "./kotlin/$bundleName.mjs", "--output-path", it.asFile.absolutePath)
    })
}

artifacts {
    add(localStackRuntime.name, bundleDirectory) {
        builtBy(bundleAdapter)
    }
}
