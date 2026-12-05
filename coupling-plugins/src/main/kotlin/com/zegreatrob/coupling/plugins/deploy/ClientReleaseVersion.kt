package com.zegreatrob.coupling.plugins.deploy

private const val NON_RELEASE_CLIENT_VERSION = "development"
private val nonReleaseVersions = setOf("", "0.0.0", "unspecified")

fun clientReleaseVersion(projectVersion: String): String = projectVersion.trim()
    .takeUnless { it in nonReleaseVersions || it.contains("SNAPSHOT", ignoreCase = true) }
    ?: NON_RELEASE_CLIENT_VERSION

fun isClientRelease(projectVersion: String): Boolean = clientReleaseVersion(projectVersion) != NON_RELEASE_CLIENT_VERSION
