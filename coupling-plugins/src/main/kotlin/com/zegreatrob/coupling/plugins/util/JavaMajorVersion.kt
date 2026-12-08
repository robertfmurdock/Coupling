package com.zegreatrob.coupling.plugins.util

import org.gradle.api.Project

// The repository's `.java-version` is the single Java version source; GitHub Actions setup-java reads it too.
fun Project.javaMajorVersion(): Int = providers
    .fileContents(rootProject.layout.projectDirectory.file(".java-version"))
    .asText
    .get()
    .trim()
    .toInt()
