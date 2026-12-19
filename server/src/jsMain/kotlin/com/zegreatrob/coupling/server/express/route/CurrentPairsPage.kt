package com.zegreatrob.coupling.server.express.route

import com.zegreatrob.coupling.server.express.Config
import com.zegreatrob.coupling.server.external.express.Handler
import js.promise.await
import kotlinx.coroutines.launch
import web.http.fetch

private const val DASHBOARD_ORIGIN = "https://dashboard.zegreatrob.com"
private val releaseFile = Regex("""/widgets/current-pairs/(\d+\.\d+\.\d+)/(index\.html|security\.txt)""")
private val retiredVersions = emptySet<String>()

internal fun currentPairsSource(
    path: String,
    assets: String?,
    enabled: Boolean,
    retired: Set<String> = retiredVersions,
): String? {
    if (!enabled || assets == null) return null
    val (version, file) = releaseFile.matchEntire(path)?.destructured ?: return null
    if (version in retired) return null
    return "${assets.removeSuffix("/shared")}/$version/widgets/current-pairs/$file"
}

fun currentPairsPage(): Handler = { request, response, _ ->
    val url = currentPairsSource(request.path, Config.clientAssetsUrl, Config.prereleaseMode)
    response.setHeader("Cache-Control", "no-store")
    if (url == null) {
        response.sendStatus(404)
    } else {
        request.scope.launch {
            try {
                val file = fetch(url).value
                if (!file.ok || file.redirected) {
                    response.sendStatus(404)
                } else {
                    response.setHeader("Access-Control-Allow-Origin", DASHBOARD_ORIGIN)
                    response.setHeader("Content-Security-Policy", "frame-ancestors $DASHBOARD_ORIGIN")
                    response.setHeader("Referrer-Policy", "no-referrer")
                    response.setHeader("X-Content-Type-Options", "nosniff")
                    response.type(if (url.endsWith(".html")) "html" else "text/plain")
                    response.send(file.textAsync().await())
                }
            } catch (_: Exception) {
                response.sendStatus(502)
            }
        }
    }
}
