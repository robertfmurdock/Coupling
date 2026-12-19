package com.zegreatrob.coupling.plugins

import com.zegreatrob.tools.TaggerPlugin
import com.zegreatrob.tools.tagger.ReleaseVersion
import nl.littlerobots.vcu.plugin.versionSelector

plugins {
    id("nl.littlerobots.version-catalog-update")
    base
}

repositories {
    mavenCentral()
}

versionCatalogUpdate {
    val rejectRegex = "^[0-9.]+[0-9](-RC|-M[0-9]*|-RC[0-9]*.*|-beta.*|-Beta.*|-alpha.*|-dev.*|-rc\\.[0-9]*.*|-rc[0-9]*)$".toRegex()
    // The 5.11.1 plugin markers resolve, but digger-gradle, digger-guide and work-cards-core-jvm are missing.
    val excludedVersions = setOf(
        "com.zegreatrob.tools.digger:com.zegreatrob.tools.digger.gradle.plugin:5.11.1",
        "com.zegreatrob.tools.work-cards:com.zegreatrob.tools.work-cards.gradle.plugin:5.11.1",
    )
    versionSelector { versionCandidate ->
        !rejectRegex.matches(versionCandidate.candidate.version) &&
            versionCandidate.candidate.displayName !in excludedVersions
    }
}

rootProject.apply<TaggerPlugin>()

tasks {
    rootProject
        .tasks
        .withType(ReleaseVersion::class.java)
        .named("release").configure {
            dependsOn(check)
        }
}
