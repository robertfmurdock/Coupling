package com.zegreatrob.coupling.client

import com.apollographql.apollo.api.Query
import com.apollographql.apollo.api.composeJsonRequest
import com.apollographql.apollo.api.json.buildJsonString
import com.apollographql.apollo.api.json.jsonReader
import com.apollographql.apollo.api.parseResponse
import com.zegreatrob.coupling.sdk.gql.GqlQuery
import kotlinx.coroutines.await
import okio.Buffer
import kotlin.js.Promise

internal class DashboardQueryDispatcher(private val request: (String) -> Promise<Any>) : GqlQuery.Dispatcher {
    override suspend fun <D : Query.Data> perform(query: GqlQuery<D>): D = query.query.dashboardResponse(request(query.query.dashboardBody()).await())
}

internal fun Query<*>.dashboardBody() = buildJsonString { composeJsonRequest(this) }

internal fun <D : Query.Data> Query<D>.dashboardResponse(reply: Any): D {
    val reader = Buffer().writeUtf8(JSON.stringify(reply)).jsonReader()
    return parseResponse(reader).dataAssertNoErrors
}
