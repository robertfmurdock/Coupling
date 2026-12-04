package com.zegreatrob.coupling.client.party

import com.zegreatrob.coupling.client.gql.PartyListQuery
import com.zegreatrob.coupling.client.routing.CouplingQuery
import com.zegreatrob.coupling.client.routing.PageProps
import com.zegreatrob.coupling.client.routing.RouteLifecycle
import com.zegreatrob.coupling.sdk.gql.GqlQuery
import com.zegreatrob.coupling.sdk.mapper.toDomain
import com.zegreatrob.minreact.nfc
import js.lazy.Lazy
import react.useMemo

@Lazy
val PartyListPage by nfc<PageProps> { props ->
    val routeLifecycle = useMemo(Unit) { RouteLifecycle("/parties/") }
    CouplingQuery(
        commander = props.commander,
        query = GqlQuery(PartyListQuery()),
        routeTraceId = routeLifecycle.navigationId,
        onRouteQueryUnavailable = routeLifecycle::queryUnavailable,
    ) { _, _, result ->
        PartyList {
            parties = result.partyList.map { it.partyDetails.toDomain() }
            onReady = { routeLifecycle.ready(actionUsable = true) }
        }
    }
}
