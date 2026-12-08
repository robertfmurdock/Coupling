package com.zegreatrob.coupling.plugins.cleanup

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class DeadCodeCandidatesTest {
    private val root = createTempDirectory("dead-code-candidates").toFile()

    @Test
    fun `a declaration used from the same package without an import is not a candidate`() {
        val partyIdPinId = source("server/pin/PartyIdPinId.kt", "data class PartyIdPinId(val partyId: String, val pinId: String)\n")
        source("server/pin/PinIdDeleteSyntax.kt", "fun delete(id: PartyIdPinId) = Unit\n")

        assertEquals(emptyList(), candidatesIn(partyIdPinId))
    }

    @Test
    fun `an extension function used by its function name is not a candidate`() {
        val userGetSyntax = source(
            "server/user/UserGetSyntax.kt",
            "suspend fun <T : UserRepository> T.loadUser(id: String) = getUser(id)\n",
        )
        source("server/user/UserQuery.kt", "suspend fun query(repository: UserRepository) = repository.loadUser(\"1\")\n")

        assertEquals(emptyList(), candidatesIn(userGetSyntax))
    }

    @Test
    fun `a file whose public declarations are referenced nowhere else is a candidate`() {
        val unused = source(
            "server/Unused.kt",
            """
            @Suppress("unused")
            internal data class Forgotten(val value: Int)

            val Forgotten.doubled: Int get() = value * 2

            private fun helper() = Unit
            """.trimIndent(),
        )
        source("server/Other.kt", "fun other() = Unit\n")

        assertEquals(listOf(unused), candidatesIn(unused))
    }

    @Test
    fun `one referenced declaration keeps the whole file`() {
        val partlyUsed = source("server/PartlyUsed.kt", "fun used() = Unit\n\nfun unused() = Unit\n")
        source("server/Caller.kt", "fun caller() = used()\n")

        assertEquals(emptyList(), candidatesIn(partlyUsed))
    }

    @Test
    fun `entry points, exported declarations and test classes are not candidates`() {
        val main = source("cli/Main.kt", "fun main() = Unit\n")
        val exported = source("client/Exported.kt", "@JsExport\nclass Exported\n")
        val test = source("server/UnusedTest.kt", "class UnusedTest\n")
        val discoveredTest = source("e2e/CaptureFixture.kt", "class CaptureFixture {\n    @Test\n    fun capture() = Unit\n}\n")

        assertEquals(emptyList(), candidatesIn(main, exported, test, discoveredTest))
    }

    @Test
    fun `generated sources do not count as references`() {
        val unused = source("server/Generated.kt", "class OnlyGenerated\n")
        source("server/build/generated/Uses.kt", "val x = OnlyGenerated()\n")

        assertEquals(listOf(unused), candidatesIn(unused))
    }

    private fun candidatesIn(vararg focusFiles: File) = deadCodeCandidates(
        focusFiles = focusFiles.toList(),
        sourceFiles = kotlinSourceFiles(root),
    )

    private fun source(path: String, text: String) = root.resolve(path).apply {
        parentFile.mkdirs()
        writeText(text)
    }
}
