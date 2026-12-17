import com.zegreatrob.coupling.plugins.js.npmConstrained
import org.jmailen.gradle.kotlinter.tasks.FormatTask
import org.jmailen.gradle.kotlinter.tasks.LintTask

plugins {
    id("com.zegreatrob.jsmints.plugins.minreact")
    id("com.zegreatrob.jsmints.plugins.wrapper")
    id("com.zegreatrob.coupling.plugins.jstools")
    alias(libs.plugins.seskar)
}

kotlin {
    js {
        nodejs()
        useEsModules()
        compilerOptions { target = "es2015" }
        compilations.named("test") {
            packageJson {
                customField("mocha", mapOf("require" to "global-jsdom/register"))
            }
        }
    }
}

tasks {
    withType<FormatTask> {
        dependsOn("kspKotlinJs")
    }
    withType<LintTask> {
        dependsOn("kspKotlinJs")
    }
}

kotlin.sourceSets.jsMain {
    dependencies {
        npmConstrained("@nivo/bar")
        npmConstrained("@nivo/boxplot")
        npmConstrained("@nivo/core")
        npmConstrained("@nivo/heatmap")
        npmConstrained("@nivo/line")
        npmConstrained("d3")
        npmConstrained("d3-array")
        npmConstrained("d3-color")
        npmConstrained("d3-selection")
        npmConstrained("recharts")
    }
}

kotlin.sourceSets.jsTest {
    dependencies {
        npmConstrained("jsdom")
        npmConstrained("global-jsdom")
    }
}

dependencies {
    jsMainImplementation(project(":libraries:json"))
    jsMainImplementation(project(":libraries:model"))
    jsMainImplementation("com.zegreatrob.jsmints:minreact")
    jsMainImplementation("org.jetbrains.kotlin-wrappers:kotlin-emotion-styled")
    jsMainImplementation("org.jetbrains.kotlin-wrappers:kotlin-react")
    jsMainImplementation("org.jetbrains.kotlin-wrappers:kotlin-react-dom")

    jsTestImplementation(project(":libraries:stub-model"))
    jsTestImplementation(project(":libraries:test-action"))
    jsTestImplementation(project(":libraries:test-logging"))
    jsTestImplementation(project(":libraries:test-react"))
    jsTestImplementation("com.zegreatrob.testmints:async")
    jsTestImplementation("com.zegreatrob.testmints:minspy")
}
