package com.zegreatrob.coupling.client

import com.zegreatrob.coupling.client.components.CouplingImages
import com.zegreatrob.coupling.client.components.TiltedCards
import com.zegreatrob.coupling.client.components.player.PlayerCard
import com.zegreatrob.coupling.client.gql.DashboardContributorsQuery
import com.zegreatrob.coupling.client.gql.DashboardRosterQuery
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.sdk.gql.GqlQuery
import com.zegreatrob.coupling.sdk.mapper.toDomain
import com.zegreatrob.minreact.nfc
import com.zegreatrob.testmints.action.ActionCannon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.js.JsPlainObject
import react.Props
import react.create
import react.dom.client.createRoot
import react.dom.flushSync
import react.dom.html.ReactHTML.li
import react.dom.html.ReactHTML.span
import react.dom.html.ReactHTML.ul
import react.useEffectOnce
import react.useState
import web.aria.AriaRole
import web.aria.list
import web.cssom.Angle
import web.cssom.ClassName
import web.dom.document
import web.html.HTMLElement
import kotlin.js.Promise

@JsPlainObject
sealed external interface BuildTransfer {
    val headSha: String?
    val author: String?
    val coAuthors: Array<String>?
}

@JsPlainObject
sealed external interface RosterReply {
    val state: String
    val result: Any?
}

typealias WatchRoster = (String, (RosterReply) -> Unit) -> () -> Unit

@JsExport
fun mountContributors(
    container: HTMLElement,
    resource: String,
    data: BuildTransfer,
    request: (String) -> Promise<Any>,
    watch: WatchRoster?,
    overlay: String,
    styles: String,
): () -> Unit {
    val style = document.createElement("style")
    style.textContent = styles
    document.head.appendChild(style)
    CouplingImages.images = CouplingImages.images.copy(overlayPng = overlay)
    val root = createRoot(container)
    val widget = ContributorsWidget.create {
        partyId = PartyId(resource)
        transfer = data
        cannon = ActionCannon(DashboardQueryDispatcher(request))
        this.watch = watch
    }
    flushSync { root.render(widget) }
    return {
        root.unmount()
        style.remove()
    }
}

external interface ContributorsWidgetProps : Props {
    var partyId: PartyId
    var transfer: BuildTransfer
    var cannon: ActionCannon<GqlQuery.Dispatcher>
    var watch: WatchRoster?
}

private val ContributorsWidget by nfc<ContributorsWidgetProps> { props ->
    val transfer = props.transfer
    var roster by useState(emptyList<Player>())
    var ids by useState(emptyList<PlayerId?>())
    useEffectOnce {
        val watch = props.watch ?: return@useEffectOnce
        val query = DashboardRosterQuery(props.partyId)
        val unsubscribe = watch(query.dashboardBody()) { reply ->
            roster = query.players(reply)
        }
        try {
            awaitCancellation()
        } finally {
            unsubscribe()
        }
    }
    useEffectOnce {
        val hash = transfer.headSha ?: return@useEffectOnce
        ids = try {
            props.cannon.fire(GqlQuery(DashboardContributorsQuery(props.partyId, hash)))
                ?.party?.contributionReportByHash?.contributors.orEmpty().map { it.playerId }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }
    val credits = buildCredits(transfer.author, transfer.coAuthors.orEmpty().toList(), roster, ids)
    ul {
        className = ClassName("build-credits")
        role = AriaRole.list
        ariaLabel = "Build contributors"
        if (credits.isEmpty()) li { +"Contributors unavailable" }
        TiltedCards(credits) { angle, item ->
            +ContributorCredit.create {
                credit = item
                tilt = angle
            }
        }
    }
}

external interface ContributorCreditProps : Props {
    var credit: BuildCredit
    var tilt: Angle
}

private val ContributorCredit by nfc<ContributorCreditProps> { props ->
    val credit = props.credit
    val player = credit.player
    var failedPortrait by useState<Player?>(null)
    li {
        ariaLabel = "${credit.role}, ${credit.name}"
        if (credit.role != "Contributor") span { +credit.role }
        if (player == null || player == failedPortrait) {
            +credit.name
        } else {
            onError = { failedPortrait = player }
            PlayerCard(player, tilt = props.tilt, size = 30)
        }
    }
}

private fun DashboardRosterQuery.players(reply: RosterReply): List<Player> {
    val result = reply.result ?: return emptyList()
    if (reply.state != "received") return emptyList()
    return runCatching {
        dashboardResponse(result).party?.playerList.orEmpty().map { it.playerDetails.toDomain() }
    }.getOrDefault(emptyList())
}

data class BuildCredit(val role: String, val name: String, val player: Player?)

internal fun buildCredits(
    author: String?,
    coAuthors: List<String>,
    roster: List<Player>,
    ids: List<PlayerId?>,
): List<BuildCredit> {
    val recorded = ids.map { id -> roster.find { it.id == id } }
    if (recorded.any { it != null }) {
        return recorded.map { BuildCredit("Contributor", it?.name ?: "Unknown", it) }
    }
    fun credit(role: String, name: String) = BuildCredit(role, name, roster.singleOrNull { it.name == name })
    return listOfNotNull(author?.let { credit("Author", it) }) + coAuthors.map { credit("Co-author", it) }
}
