package com.zegreatrob.coupling.server.express.route

import com.zegreatrob.minassert.assertIsEqualTo
import kotlin.test.Test
import kotlin.test.assertNull

class CurrentPairsPageTest {
    private val assets = "https://assets.example/coupling/shared"
    private val path = "/widgets/current-pairs/1.2.3"

    @Test
    fun approvedFilesStayOnTheRequestedRelease() {
        for (file in listOf("index.html", "security.txt")) {
            currentPairsSource("$path/$file", assets, enabled = true)
                .assertIsEqualTo("https://assets.example/coupling/1.2.3/widgets/current-pairs/$file")
        }
    }

    @Test
    fun disabledAndRetiredPagesHaveNoSource() {
        assertNull(currentPairsSource("$path/index.html", assets, enabled = false))
        assertNull(currentPairsSource("$path/index.html", assets, enabled = true, retired = setOf("1.2.3")))
    }

    @Test
    fun onlyReleaseFilesCanBeLoaded() {
        for (file in listOf("grants.json", "../index.html", "%2e%2e/index.html", "index.html/extra")) {
            assertNull(currentPairsSource("$path/$file", assets, enabled = true))
        }
        assertNull(currentPairsSource("/widgets/current-pairs/latest/index.html", assets, enabled = true))
    }
}
