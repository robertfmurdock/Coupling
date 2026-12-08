package com.zegreatrob.coupling.plugins.cleanup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class BuildWarningCandidatesTest {
    private val root = "/home/runner/work/Coupling/Coupling"

    @Test
    fun `compiler, Gradle deprecation and webpack warnings become candidates once each`() {
        val log = listOf(
            "> Task :cli:generateServiceApolloIrOperations",
            "w: null: (1, 1): Apollo: Fragment 'PinDetails' is not used",
            "> Task :e2e:generateServiceApolloIrOperations",
            "w: null: (1, 1): Apollo: Fragment 'PinDetails' is not used",
            "w: file://$root/sdk/src/commonMain/kotlin/Sdk.kt:3:5 'oldCall' is deprecated.",
            "The Project.exec(Closure) method has been deprecated. This is scheduled to be removed in Gradle 10.",
            "\u001B[1m\u001B[33mWARNING\u001B[39m\u001B[22m in \u001B[1m../../node_modules/express/lib/view.js\u001B[39m\u001B[22m 81:13-25",
            "BUILD SUCCESSFUL in 7m 34s",
        )

        assertEquals(
            listOf(
                "w: null: (1, 1): Apollo: Fragment 'PinDetails' is not used",
                "w: sdk/src/commonMain/kotlin/Sdk.kt:3:5 'oldCall' is deprecated.",
                "The Project.exec(Closure) method has been deprecated. This is scheduled to be removed in Gradle 10.",
                "WARNING in ../../node_modules/express/lib/view.js 81:13-25",
            ),
            buildWarningCandidates(log, root).map { it.text },
        )
    }

    @Test
    fun `warnings in generated sources are not candidates`() {
        val log = listOf(
            "w: file://$root/libraries/json/build/generated/codegen/Types.kt:818:33 Unchecked cast of 'Any?' to 'List<String>'.",
            "w: file://$root/build/generated/Root.kt:4:1 Unchecked cast of 'Any?' to 'Int'.",
        )

        assertEquals(emptyList(), buildWarningCandidates(log, root))
    }

    @Test
    fun `a warning keeps the same id across runs and differs from other warnings`() {
        val first = buildWarningCandidates(listOf("w: null: (1, 1): Apollo: Fragment 'PinDetails' is not used"), root).single()
        val again = buildWarningCandidates(listOf("w: null: (1, 1): Apollo: Fragment 'PinDetails' is not used"), root).single()
        val other = buildWarningCandidates(listOf("w: null: (1, 1): Apollo: Fragment 'UserDetails' is not used"), root).single()

        assertEquals(first.id, again.id)
        assertNotEquals(first.id, other.id)
    }

    @Test
    fun `a source warning keeps its id when its line moves`() {
        val before = buildWarningCandidates(listOf("w: file://$root/sdk/src/Sdk.kt:3:5 'oldCall' is deprecated."), root).single()
        val after = buildWarningCandidates(listOf("w: file://$root/sdk/src/Sdk.kt:9:5 'oldCall' is deprecated."), root).single()

        assertEquals(before.id, after.id)
        assertEquals("w: sdk/src/Sdk.kt:9:5 'oldCall' is deprecated.", after.text)
    }
}
