package com.zegreatrob.coupling.server.express.middleware

import com.zegreatrob.coupling.server.express.Config
import com.zegreatrob.coupling.server.express.route.jwtMiddleware
import com.zegreatrob.coupling.server.external.compression.compression
import com.zegreatrob.coupling.server.external.express.Express

fun Express.middleware(httpResponse: Boolean = true) {
    set("port", Config.port)
    use(tracer())
    use(scope())
    if (httpResponse) {
        if (!Config.disableLogging) {
            use(logRequests())
        }
        use(staticResourcesPublic())
    }
    use(jwtMiddleware())
    if (httpResponse) use(compression())
}
