package com.zegreatrob.coupling.client

import com.zegreatrob.coupling.client.graphql.GraphiQL
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.setup
import kotlinx.browser.document
import org.w3c.dom.Element
import org.w3c.dom.HTMLIFrameElement
import org.w3c.dom.HTMLTemplateElement
import react.create
import kotlin.js.Promise
import kotlin.test.Test

class GraphiQLTest {
    @Test
    fun embeddedEditorAuthorizesItsPinnedDependenciesAndBootstrap() = setup(
        document.createElement("meta").apply {
            setAttribute("property", "csp-nonce")
            setAttribute("nonce", "documentNonce")
        },
    ) {
        document.head!!.appendChild(this)
    } exercise {
        render(GraphiQL.create { fetcher = { Promise.resolve("{}") } })
        val frame = document.querySelector("iframe[name='graphiql-frame']") as HTMLIFrameElement
        document.createElement("template").apply { innerHTML = frame.srcdoc }
    } verifyAnd { template ->
        val scripts = (template as HTMLTemplateElement).content.querySelectorAll("script")
        scripts.length.assertIsEqualTo(4)
        for (index in 0 until scripts.length) {
            (scripts.item(index) as Element).getAttribute("nonce").assertIsEqualTo("documentNonce")
        }
    } teardown {
        cleanup()
        document.head!!.removeChild(this)
    }
}
