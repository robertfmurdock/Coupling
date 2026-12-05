package com.zegreatrob.coupling.plugins.deploy

import com.zegreatrob.testmints.setup
import kotlin.test.Test
import kotlin.test.assertEquals

class ClientReleaseVersionTest {
    @Test
    fun `release versions are baked in unchanged`() = setup(object {
        val projectVersion = "1.1.974"
    }) exercise {
        clientReleaseVersion(projectVersion)
    } verify { version -> assertEquals("1.1.974", version) }

    @Test
    fun `non-release versions are baked in as development`() = setup(object {
        val projectVersions = listOf("1.1.975-SNAPSHOT", "1.1.975-snapshot", "", " ", "0.0.0", "unspecified")
    }) exercise {
        projectVersions.map(::clientReleaseVersion)
    } verify { versions -> assertEquals(List(projectVersions.size) { "development" }, versions) }

    @Test
    fun `only release versions are published`() = setup(object {
        val projectVersions = listOf("1.1.974", "1.1.975-SNAPSHOT", "", "0.0.0", "unspecified")
    }) exercise {
        projectVersions.associateWith(::isClientRelease)
    } verify { published ->
        assertEquals(
            mapOf("1.1.974" to true, "1.1.975-SNAPSHOT" to false, "" to false, "0.0.0" to false, "unspecified" to false),
            published,
        )
    }
}
