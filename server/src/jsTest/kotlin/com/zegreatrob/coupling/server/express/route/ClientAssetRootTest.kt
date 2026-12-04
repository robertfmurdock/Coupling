package com.zegreatrob.coupling.server.express.route

import com.zegreatrob.minassert.assertIsEqualTo
import kotlin.test.Test
import kotlin.test.assertFailsWith

class ClientAssetRootTest {
    @Test
    fun legacyHtmlUsesVersionedRootWithoutSharedConfiguration() {
        clientAssetRoot("<html></html>", "https://static/version", null)
            .assertIsEqualTo("https://static/version")
    }

    @Test
    fun markedHtmlUsesSharedRoot() {
        clientAssetRoot("<meta name=\"coupling-shared-assets\" content=\"1\">", "https://static/version", "https://static/shared")
            .assertIsEqualTo("https://static/shared")
    }

    @Test
    fun markedHtmlRequiresSharedRoot() {
        assertFailsWith<IllegalStateException> {
            clientAssetRoot("<meta name=\"coupling-shared-assets\" content=\"1\">", "https://static/version", null)
        }
    }

    @Test
    fun assetAndOtherClientUrlsUseTheirOwnRoots() {
        clientResourceUrl("/assets/entry.js", "https://assets.example/version", "https://assets.example/shared")
            .assertIsEqualTo("https://assets.example/shared/assets/entry.js")
        clientResourceUrl("/app/build/images/logo.png", "https://assets.example/version", "https://assets.example/shared")
            .assertIsEqualTo("https://assets.example/version/images/logo.png")
    }
}
