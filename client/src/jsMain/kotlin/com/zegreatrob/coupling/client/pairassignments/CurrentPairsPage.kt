package com.zegreatrob.coupling.client.pairassignments

import com.zegreatrob.coupling.client.components.Controls
import com.zegreatrob.coupling.client.gql.CurrentPairsPageQuery
import com.zegreatrob.coupling.client.partyPageFunction
import com.zegreatrob.coupling.client.routing.Commander
import com.zegreatrob.coupling.client.routing.CouplingQuery
import com.zegreatrob.coupling.client.routing.QueryFeedback
import com.zegreatrob.coupling.client.routing.RouteLifecycle
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.sdk.gql.GqlQuery
import com.zegreatrob.coupling.sdk.mapper.toDomain
import com.zegreatrob.minreact.nfc
import js.lazy.Lazy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import react.Key
import react.Props
import react.create
import react.useEffect
import react.useMemo

@Lazy
val CurrentPairsPage = partyPageFunction { props, partyId ->
    CurrentPairsForParty {
        key = Key(partyId.value.toString())
        this.partyId = partyId
        prerelease = props.config.prereleaseMode
        commander = props.commander
    }
}

external interface CurrentPairsProps : Props {
    var prerelease: Boolean
    var partyId: PartyId
    var commander: Commander
}

private val partyFeedback by lazy {
    QueryFeedback<CurrentPairsPageQuery.Data>(
        isUnavailable = { it.party == null },
        loading = PartyAccess.create { loading = true },
        unavailable = PartyAccess.create { loading = false },
    )
}

private val CurrentPairsForParty by nfc<CurrentPairsProps> { props ->
    val lifecycle = useMemo(Unit) { RouteLifecycle("/:partyId/pairAssignments/current/") }
    useEffect(lifecycle) {
        try {
            awaitCancellation()
        } catch (cancelled: CancellationException) {
            lifecycle.queryUnavailable(cancelled)
            throw cancelled
        }
    }
    CouplingQuery(
        commander = props.commander,
        query = GqlQuery(CurrentPairsPageQuery(props.partyId)),
        routeTraceId = lifecycle.navigationId,
        feedback = if (props.prerelease) partyFeedback else null,
        onRouteQueryUnavailable = lifecycle::queryUnavailable,
    ) { reload, dispatchFunc, result ->
        val party = result.party
        if (party == null) {
            lifecycle.queryUnavailable(null)
            return@CouplingQuery
        }
        SocketedPairAssignments(
            party = party.partyDetails.toDomain(),
            boost = party.boost?.boostDetails?.toDomain(),
            players = party.playerList.map { it.playerDetails.toDomain() },
            pairAssignments = party.currentPairingSet?.pairingSetDetails?.toDomain(),
            controls = Controls(dispatchFunc, reload),
            allowSave = false,
            onReady = lifecycle::ready,
        )
    }
}
