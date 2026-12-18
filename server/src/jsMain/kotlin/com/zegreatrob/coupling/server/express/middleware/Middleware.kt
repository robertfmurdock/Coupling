package com.zegreatrob.coupling.server.express.middleware

import com.zegreatrob.coupling.server.express.Config
import com.zegreatrob.coupling.server.express.route.jwtMiddleware
import com.zegreatrob.coupling.server.external.compression.compression
import com.zegreatrob.coupling.server.external.express.Express

fun Express.middleware(allowReadOnly: Boolean = false) {
    use(tracer())
    use(scope())
    if (!Config.disableLogging) {
        use(logRequests())
    }
    use(staticResourcesPublic())
    use(jwtMiddleware(allowReadOnly))
    use { error, _, response, next ->
        if (error.name == "UnauthorizedError") response.sendStatus(401) else next(error)
    }
    use(compression())
}
