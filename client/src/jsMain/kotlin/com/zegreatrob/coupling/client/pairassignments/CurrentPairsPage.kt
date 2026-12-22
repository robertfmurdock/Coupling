package com.zegreatrob.coupling.client.pairassignments

import com.zegreatrob.coupling.client.components.Controls
import com.zegreatrob.coupling.client.demo.LoadingPage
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
        commander = props.commander
        prerelease = props.config.prereleaseMode
    }
}

external interface CurrentPairsProps : Props {
    var partyId: PartyId
    var commander: Commander
    var prerelease: Boolean
}

private val plainFeedback by lazy {
    QueryFeedback<CurrentPairsPageQuery.Data>(
        isUnavailable = { it.party == null },
        loading = LoadingPage.create(),
        unavailable = PartyRecovery.create(),
    )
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
        feedback = if (props.prerelease) plainFeedback else partyFeedback,
        onRouteQueryUnavailable = lifecycle::queryUnavailable,
    ) { reload, dispatchFunc, result ->
        val party = checkNotNull(result.party)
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
