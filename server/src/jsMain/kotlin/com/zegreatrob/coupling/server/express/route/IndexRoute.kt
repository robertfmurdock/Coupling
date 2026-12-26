package com.zegreatrob.coupling.server.express.route

import com.zegreatrob.coupling.model.user.UserDetails
import com.zegreatrob.coupling.model.user.UserId
import com.zegreatrob.coupling.server.express.Config
import com.zegreatrob.coupling.server.express.env
import com.zegreatrob.coupling.server.external.express.Express
import com.zegreatrob.coupling.server.external.express.Handler
import com.zegreatrob.coupling.server.external.parse5htmlrewritingstream.RewritingStream
import com.zegreatrob.coupling.server.external.parse5htmlrewritingstream.Tag
import com.zegreatrob.coupling.server.external.stream.Readable
import js.coroutines.promise
import js.promise.await
import js.promise.catch
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotools.types.text.toNotBlankString
import node.buffer.BufferEncoding
import node.buffer.base64
import node.crypto.randomBytes
import web.http.fetch

internal fun clientAssetRoot(html: String, clientUrl: String, sharedUrl: String?): String = if ("coupling-shared-assets" in html) {
    checkNotNull(sharedUrl?.takeUnless(String::isBlank)) { "CLIENT_ASSETS_URL is required for shared client assets" }
} else {
    clientUrl
}

internal fun clientResourceUrl(value: String, clientUrl: String, assetRoot: String): String = value
    .replace("/assets", "$assetRoot/assets")
    .replace("/app/build", clientUrl)

val indexHtmlPromise
    get() = MainScope().promise {
        fetch("${Config.clientUrl}/index.html")
            .value
            .also {
                if (!it.ok) {
                    throw Exception("Unable to fetch index.html from ${Config.clientUrl}\n${it.statusText}")
                }
            }
            .textAsync()
            .await()
    }

fun Express.indexRoute(): Handler = { _, response, _ ->
    indexHtmlPromise.then { indexHtml ->
        val assetRoot = clientAssetRoot(indexHtml, Config.clientUrl, Config.clientAssetsUrl)
        val nonce = randomBytes(24).toString(BufferEncoding.base64)
        response.setHeader("Cache-Control", "no-store")
        response.setHeader("Content-Security-Policy-Report-Only", "script-src 'nonce-$nonce' 'strict-dynamic'; base-uri 'none'; object-src 'none'")
        response.type("html")
        val indexStream = Readable.from(arrayOf(indexHtml))

        val rewritingStream = RewritingStream()
        var replaceNextText: String? = null
        rewritingStream.on("startTag") { tag ->

            rewriteLinksToStaticResources(tag, assetRoot)
            tag.attrs.firstOrNull { it.name == "nonce" && it.value == "__CSP_NONCE__" }?.value = nonce

            rewritingStream.emitStartTag(tag)

            if (tag.tagName == "title") {
                replaceNextText = Config.appTitle.replace("&", "&amp;").replace("<", "&lt;")
            }
            if (tag.tagName == "head") {
                rewritingStream.emitRaw(injectVariablesForClient(assetRoot, nonce))
            }
        }

        rewritingStream.on("text") { _, raw ->
            val text = replaceNextText
            if (text != null) {
                rewritingStream.emitRaw(text).also { replaceNextText = null }
            } else {
                rewritingStream.emitRaw(raw)
            }
        }

        rewritingStream.on("endTag") { tag ->
            rewritingStream.emitEndTag(tag)
        }

        indexStream.pipe(rewritingStream).pipe(response)
    }.catch { error ->
        println("Unable to serve client index: $error")
        response.sendStatus(500)
    }
}

private fun rewriteLinksToStaticResources(tag: Tag, assetRoot: String) {
    tag.attrs = tag.attrs.map { attribute ->
        attribute.apply {
            this.value = clientResourceUrl(this.value, Config.clientUrl, assetRoot)
        }
    }.toTypedArray()
}

private fun Express.injectVariablesForClient(assetRoot: String, nonce: String) = """<script nonce="$nonce">
    window.prereleaseMode = ${Config.prereleaseMode};
    window.auth0ClientId = ${scriptString(Config.AUTH0_CLIENT_ID)};
    window.auth0Domain = ${scriptString(Config.AUTH0_DOMAIN)};
    window.basename = ${scriptString(Config.clientBasename)};
    window.expressEnv = ${scriptString(env)};
    window.webpackPublicPath = ${scriptString(assetRoot + "/")};
    window.websocketHost = ${scriptString(Config.websocketHost + "/")};
    </script>
""".trimIndent()

private fun scriptString(value: String) = JSON.stringify(value).replace("<", "\\u003c")

fun healthRoute(): Handler = { request, response, _ ->
    request.setUser(
        UserDetails(
            UserId("HealthCheck".toNotBlankString().getOrThrow()),
            "-".toNotBlankString().getOrThrow(),
            connectedEmails = emptySet(),
            emptySet(),
            null,
            null,
        ),
    )
    request.scope.launch {
        request.commandDispatcher()
    }.invokeOnCompletion { error ->
        response.sendStatus(if (error == null) 200 else 500)
            .also { error?.let { println("exception ${error.message}") } }
            .also { error?.printStackTrace() }
    }
}
