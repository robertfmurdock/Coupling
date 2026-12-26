package com.zegreatrob.coupling.client

import com.zegreatrob.coupling.client.components.CouplingImages
import com.zegreatrob.coupling.client.components.pairassignments.assignedPairCards
import com.zegreatrob.coupling.client.components.pairassignments.overlayUpdatedPlayers
import com.zegreatrob.coupling.client.components.player.PlayerCard
import com.zegreatrob.coupling.client.demo.LoadingScreen
import com.zegreatrob.coupling.client.demo.WidgetDance
import com.zegreatrob.coupling.client.gql.DashboardPairsQuery
import com.zegreatrob.coupling.client.pairassignments.AccessDance
import com.zegreatrob.coupling.model.pairassignmentdocument.PinnedCouplingPair
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.sdk.gql.GqlQuery
import com.zegreatrob.coupling.sdk.mapper.toDomain
import com.zegreatrob.minreact.nfc
import com.zegreatrob.react.dataloader.DataLoadState
import com.zegreatrob.react.dataloader.DataLoader
import com.zegreatrob.react.dataloader.ResolvedState
import com.zegreatrob.testmints.action.ActionCannon
import kotlinx.coroutines.awaitCancellation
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
import react.useLayoutEffect
import react.useRef
import react.useState
import web.cssom.color.transparent
import web.dom.document
import web.dom.visibilityChangeEvent
import web.events.addHandler
import web.html.HTMLElement
import web.window.resizeEvent
import web.window.window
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
    useCardScale(props.panel, reading?.groups)
    when {
        reading != null && reading.deadline > now -> currentPairsCards(reading.groups)

        window.asDynamic().prereleaseMode == true -> WidgetDance {
            loading = visible == null
        }

        visible == null -> LoadingScreen()

        else -> AccessDance {
            rob = CouplingImages.images.robPng
            autumn = CouplingImages.images.autumnPng
        }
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

private fun useCardScale(panel: HTMLElement, groups: List<PinnedCouplingPair>?) {
    useLayoutEffect(panel, groups) {
        if (groups.isNullOrEmpty()) return@useLayoutEffect
        // Allow for each card's rounded borders plus 10px padding and 4px margin per group.
        val widths = groups.map { 14 + 82 * it.pinnedPlayers.toList().size }
        fun resize() {
            val scale = cardScale(widths, panel.clientWidth, panel.clientHeight)
            panel.style.setProperty("--card-scale", scale.toString())
        }
        resize()
        val unsubscribe = window.resizeEvent.addHandler { resize() }
        try {
            awaitCancellation()
        } finally {
            unsubscribe()
            panel.style.removeProperty("--card-scale")
        }
    }
}

// Find the largest common scale that fits whole groups in order, without measuring each trial in the DOM.
private fun cardScale(widths: List<Int>, width: Int, height: Int): Double {
    var low = 0.0
    var high = minOf(1.4, width.toDouble() / widths.max())
    repeat(10) {
        val scale = (low + high) / 2
        val rows = rowsNeeded(widths, scale, width)
        // Include room for tilted portraits and labels, plus the 4px gap between rows.
        if (rows * 120 * scale + (rows - 1) * 4 <= height) low = scale else high = scale
    }
    return low
}

private fun rowsNeeded(widths: List<Int>, scale: Double, width: Int): Int {
    var rows = 1
    var used = 0.0
    for (group in widths) {
        if (used + group * scale > width) {
            rows++
            used = 0.0
        }
        used += group * scale + 4
    }
    return rows
}
