package com.zegreatrob.coupling.plugins.deploy

private val nonReleaseVersions = setOf("", "0.0.0", "unspecified")

fun clientReleaseVersion(projectVersion: String): String = projectVersion.trim()
    .takeUnless { it in nonReleaseVersions || it.contains("SNAPSHOT", ignoreCase = true) }
    ?: "development"
