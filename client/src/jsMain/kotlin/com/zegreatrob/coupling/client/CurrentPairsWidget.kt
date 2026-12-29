package com.zegreatrob.coupling.client

import com.zegreatrob.coupling.client.components.CouplingImages
import com.zegreatrob.coupling.client.components.pairassignments.assignedPairCards
import com.zegreatrob.coupling.client.components.pairassignments.overlayUpdatedPlayers
import com.zegreatrob.coupling.client.components.player.PlayerCard
import com.zegreatrob.coupling.client.demo.WidgetDance
import com.zegreatrob.coupling.client.gql.DashboardPairsQuery
import com.zegreatrob.coupling.model.pairassignmentdocument.PinnedCouplingPair
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.sdk.gql.GqlQuery
import com.zegreatrob.coupling.sdk.mapper.toDomain
import com.zegreatrob.minreact.nfc
import com.zegreatrob.react.dataloader.DataLoadState
import com.zegreatrob.react.dataloader.DataLoader
import com.zegreatrob.react.dataloader.ResolvedState
import com.zegreatrob.testmints.action.ActionCannon
import kotlinx.coroutines.delay
import kotlinx.js.JsPlainObject
import react.ChildrenBuilder
import react.Props
import react.create
import react.dom.client.createRoot
import react.dom.flushSync
import react.useEffect
import react.useEffectEvent
import react.useEffectOnce
import react.useRef
import react.useState
import web.cssom.color.transparent
import web.dom.document
import web.dom.visibilityChangeEvent
import web.events.addHandler
import web.html.HTMLElement
import kotlin.js.Promise
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@JsPlainObject
sealed external interface WidgetAssets {
    val rob: String
    val autumn: String
    val overlay: String
    val styles: String
}

@JsExport
fun mountCurrentPairs(
    container: HTMLElement,
    resource: String,
    request: (String) -> Promise<Any>,
    assets: WidgetAssets,
): () -> Unit {
    val style = document.createElement("style")
    style.textContent = assets.styles
    document.head.appendChild(style)
    CouplingImages.images = CouplingImages.images.copy(robPng = assets.rob, autumnPng = assets.autumn, overlayPng = assets.overlay)
    val root = createRoot(container)
    val widget = CurrentPairsWidget.create {
        cannon = ActionCannon(DashboardQueryDispatcher(request))
        partyId = PartyId(resource)
        panel = container
    }
    flushSync { root.render(widget) }
    return {
        root.unmount()
        style.remove()
    }
}

external interface CurrentPairsWidgetProps : Props {
    var cannon: ActionCannon<GqlQuery.Dispatcher>
    var partyId: PartyId
    var panel: HTMLElement
}

private val CurrentPairsWidget by nfc<CurrentPairsWidgetProps> { props ->
    val query = GqlQuery(DashboardPairsQuery(props.partyId))
    val reload = useRef<() -> Unit>(null)
    DataLoader(
        getDataAsync = { tools ->
            reload.current = tools.reloadData
            val deadline = Clock.System.now() + 1.minutes
            props.cannon.fire(query)?.party
                ?.takeIf { Clock.System.now() < deadline }
                ?.let { PairsReading(it.currentGroups(), deadline) }
        },
        errorData = { null },
        child = { state ->
            CurrentPairsReading.create {
                this.state = state
                panel = props.panel
                refresh = { reload.current?.invoke() }
            }
        },
    )
}

private fun DashboardPairsQuery.Party.currentGroups() = currentPairingSet?.pairingSetDetails
    ?.toDomain()
    ?.overlayUpdatedPlayers(playerList.map { it.playerDetails.toDomain() })
    ?.pairs?.toList().orEmpty()

data class PairsReading(val groups: List<PinnedCouplingPair>, val deadline: Instant)

external interface CurrentPairsReadingProps : Props {
    var panel: HTMLElement
    var state: DataLoadState<PairsReading?>
    var refresh: () -> Unit
}

private val CurrentPairsReading by nfc<CurrentPairsReadingProps> { props ->
    val resolved = props.state as? ResolvedState
    // A refresh keeps the previous result visible only for the rest of its original minute.
    var previous by useState<ResolvedState<PairsReading?>?>(null)
    val visible = resolved ?: previous
    val reading = visible?.result
    val now = useDashboardRefresh(reading?.deadline) {
        if (resolved != null) {
            previous = resolved
            props.refresh()
        }
    }
    // Include each card’s rounded borders plus 10px padding and 4px margin per group.
    useCardScale(props.panel, reading?.groups.orEmpty().map { 14 + 82 * it.pinnedPlayers.toList().size })
    if (reading != null && reading.deadline > now) {
        currentPairsCards(reading.groups)
    } else {
        WidgetDance { loading = visible == null }
    }
}

private fun useDashboardRefresh(deadline: Instant?, reload: () -> Unit): Instant {
    var now by useState { Clock.System.now() }
    val refresh = useEffectEvent<() -> Unit> {
        flushSync {
            now = Clock.System.now()
            reload()
        }
    }
    useEffect(deadline) {
        if (deadline != null) {
            delay(deadline - Clock.System.now())
            now = Clock.System.now()
        }
    }
    useEffectOnce {
        val unsubscribe = document.visibilityChangeEvent.addHandler { if (!document.hidden) refresh() }
        try {
            while (true) {
                delay(30.seconds)
                refresh()
            }
        } finally {
            unsubscribe()
        }
    }
    return now
}

private fun ChildrenBuilder.currentPairsCards(groups: List<PinnedCouplingPair>) {
    if (groups.isEmpty()) {
        +"No current pairs"
        return
    }
    groups.forEach { group ->
        assignedPairCards(group, backdropColor = transparent) { (player), tilt ->
            PlayerCard(player, size = 68, tilt = tilt)
        }
    }
}
