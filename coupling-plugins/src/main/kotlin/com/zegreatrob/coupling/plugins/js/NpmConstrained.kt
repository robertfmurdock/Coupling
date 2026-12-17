package com.zegreatrob.coupling.plugins.js

import com.fasterxml.jackson.databind.ObjectMapper
import org.jetbrains.kotlin.gradle.plugin.KotlinDependencyHandler

fun KotlinDependencyHandler.npmConstrained(name: String) {
    val packageJson = project.project(":libraries:js-dependencies").file("package.json")
    val versions = ObjectMapper().readTree(packageJson).required("dependencies")
    npm(name, versions.required(name).asText())
}
