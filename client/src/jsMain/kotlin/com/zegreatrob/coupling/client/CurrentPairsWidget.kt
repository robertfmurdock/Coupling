package com.zegreatrob.coupling.client

import com.zegreatrob.coupling.client.components.CouplingImages
import com.zegreatrob.coupling.client.components.pairassignments.assignedPairCards
import com.zegreatrob.coupling.client.components.player.PlayerCard
import com.zegreatrob.coupling.client.demo.LoadingScreen
import com.zegreatrob.coupling.client.gql.DashboardPairsQuery
import com.zegreatrob.coupling.client.pairassignments.AccessDance
import com.zegreatrob.coupling.model.pairassignmentdocument.CouplingPair
import com.zegreatrob.coupling.model.pairassignmentdocument.withPins
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.coupling.sdk.gql.GqlQuery
import com.zegreatrob.minreact.nfc
import com.zegreatrob.react.dataloader.DataLoadState
import com.zegreatrob.react.dataloader.DataLoader
import com.zegreatrob.react.dataloader.ResolvedState
import com.zegreatrob.testmints.action.ActionCannon
import kotlinx.coroutines.delay
import kotlinx.js.JsPlainObject
import react.ChildrenBuilder
import react.Key
import react.Props
import react.create
import react.dom.client.createRoot
import react.dom.flushSync
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.img
import react.useEffect
import react.useEffectEvent
import react.useEffectOnce
import react.useRef
import react.useState
import web.dom.document
import web.dom.visibilityChangeEvent
import web.events.addHandler
import web.html.HTMLElement
import web.html.Hidden
import web.html.`false`
import web.html.`true`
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
        prerelease = container.hasAttribute("data-prerelease")
        cannon = ActionCannon(DashboardQueryDispatcher(request))
        partyId = PartyId(resource)
    }
    flushSync { root.render(widget) }
    return {
        root.unmount()
        style.remove()
    }
}

external interface CurrentPairsWidgetProps : Props {
    var prerelease: Boolean
    var cannon: ActionCannon<GqlQuery.Dispatcher>
    var partyId: PartyId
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
                prerelease = props.prerelease
                refresh = { reload.current?.invoke() }
            }
        },
    )
}

data class PairsReading(val groups: List<CouplingPair>, val deadline: Instant)

external interface CurrentPairsReadingProps : Props {
    var state: DataLoadState<PairsReading?>
    var prerelease: Boolean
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
    when {
        visible == null -> if (props.prerelease) LoadingScreen() else +"Loading pairs…"

        reading == null || reading.deadline <= now -> AccessDance {
            rob = CouplingImages.images.robPng
            autumn = CouplingImages.images.autumnPng
        }

        else -> currentPairsCards(reading.groups)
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

private fun ChildrenBuilder.currentPairsCards(groups: List<CouplingPair>) {
    if (groups.isEmpty()) {
        +"No current pairs"
        return
    }
    groups.forEach { group ->
        assignedPairCards(group.withPins()) { (player), tilt ->
            PlayerCard(player, size = 68, tilt = tilt, portrait = portrait(player))
        }
    }
}

private fun portrait(player: Player) = div.create {
    asDynamic()["data-initial"] = player.name.take(1)
    player.imageURL?.let { url ->
        img {
            key = Key(url)
            alt = ""
            src = url
            hidden = Hidden.`true`
            onLoad = { it.currentTarget.hidden = Hidden.`false` }
        }
    }
}
