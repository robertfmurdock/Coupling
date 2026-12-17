import com.zegreatrob.coupling.plugins.js.npmConstrained
import com.zegreatrob.coupling.plugins.js.NodeExec
import com.zegreatrob.coupling.plugins.js.setup
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.tasks.Kotlin2JsCompile
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.jetbrains.kotlin.gradle.tasks.KotlinCompileCommon
import org.jmailen.gradle.kotlinter.tasks.FormatTask
import org.jmailen.gradle.kotlinter.tasks.LintTask

plugins {
    id("com.zegreatrob.coupling.plugins.jstools")
    kotlin("plugin.serialization")
}
kotlin {
    jvm()
    js {
        nodejs()
    }
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    compilerOptions {
        allWarningsAsErrors = false
    }
    sourceSets {
        commonMain { kotlin.srcDir("build/generated/codegen") }
    }
}

kotlin.sourceSets.jsTest {
    dependencies {
        npmConstrained("@graphql-codegen/cli")
        npmConstrained("@graphql-codegen/kotlin")
        npmConstrained("@graphql-codegen/java-common")
        npmConstrained("@graphql-codegen/plugin-helpers")
        npmConstrained("@graphql-codegen/visitor-plugin-common")
    }
}

dependencies {
    commonMainApi(project(":libraries:model"))
    commonMainImplementation("io.ktor:ktor-client-content-negotiation")
    commonMainImplementation("io.ktor:ktor-client-core")
    commonMainImplementation("io.ktor:ktor-client-logging")
    commonMainImplementation("io.ktor:ktor-serialization-kotlinx-json")
    commonMainImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-core")
    commonMainImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json")
    commonMainImplementation("org.kotools:types-kotlinx-serialization")

    commonTestImplementation(project(":libraries:test-logging"))
    commonTestImplementation(project(":libraries:stub-model"))
    commonTestImplementation("com.zegreatrob.testmints:standard")
    commonTestImplementation("com.zegreatrob.testmints:minassert")
    commonTestImplementation("org.jetbrains.kotlin:kotlin-test")

    "jvmMainImplementation"(kotlin("reflect"))
    "jvmTestImplementation"("org.junit.jupiter:junit-jupiter-api")
    "jvmTestImplementation"("org.junit.jupiter:junit-jupiter-engine")

}

tasks {
    val gqlCodeGen = register<NodeExec>( "gqlCodeGen") {
        dependsOn(
            "jsPackageJson",
            ":kotlinNpmInstall",
        )
        setup(project)
        nodeCommand.set("graphql-codegen")
        inputs.file("codegen.yml")
        inputs.dir("../../server/src/jsMain/resources")
        outputs.dir(file("build/generated/codegen"))
    }
    withType(KotlinCompileCommon::class) {
        dependsOn(gqlCodeGen)
    }
    withType(KotlinCompile::class) {
        dependsOn(gqlCodeGen)
    }
    withType(Kotlin2JsCompile::class) {
        dependsOn(gqlCodeGen)
    }
    withType<FormatTask> {
        dependsOn(gqlCodeGen)
    }
    withType<LintTask> {
        dependsOn(gqlCodeGen)
    }
}
