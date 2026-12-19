package com.zegreatrob.coupling.server.express.route

import com.zegreatrob.coupling.server.CommandDispatcher
import com.zegreatrob.coupling.server.external.express.Express
import com.zegreatrob.coupling.server.external.express.raw
import com.zegreatrob.coupling.server.external.express.urlencoded
import com.zegreatrob.coupling.server.external.graphql.GraphQLSchema
import com.zegreatrob.coupling.server.external.graphql.http.GqlHttpExpressOptions
import com.zegreatrob.coupling.server.external.graphql.http.createHandler
import com.zegreatrob.coupling.server.graphql.unifiedSchema
import kotlinx.coroutines.CoroutineScope
import kotlin.js.json

fun Express.routes() {
    get("/", indexRoute())
    get("/widgets/current-pairs/*file", currentPairsPage())
    get("/latest-cli", cliRoute())
    get("/api/health", healthRoute())
    use(userLoadingMiddleware())
    post(
        "/api/integration/slack/command",
        raw(json("type" to "*/*")),
        verifySlackSignature(),
        slackCommandResponse(),
    )
    all("/api/*path", apiGuard())
    use("/api/graphql", urlencoded(json("extended" to true)), com.zegreatrob.coupling.server.external.express.json())
    val schema = unifiedSchema()
    val full = graphqlHandler(schema)
    val readOnly = graphqlHandler(GraphQLSchema(schema.toConfig().add(json("mutation" to null))))
    use("/api/graphql") { request, response, next ->
        val handler = if (request.isReadOnlySecret) readOnly else full
        handler(request, response, next)
    }
    get("*path", indexRoute())
}

private fun graphqlHandler(schema: GraphQLSchema) = createHandler(
    GqlHttpExpressOptions(
        schema = schema,
        context = { request -> CouplingContext(request.raw.scope, request.raw.commandDispatcher) },
    ),
)

data class CouplingContext(val scope: CoroutineScope, val commandDispatcher: CommandDispatcher)
