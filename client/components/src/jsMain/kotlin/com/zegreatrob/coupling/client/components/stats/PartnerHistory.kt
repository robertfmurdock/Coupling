package com.zegreatrob.coupling.client.components.stats

import com.zegreatrob.coupling.client.components.graphing.external.d3.scale.chromatic.schemeCategory10
import com.zegreatrob.coupling.client.components.graphing.external.d3.scale.scaleOrdinal
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.displayName
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import emotion.react.css
import kotlinx.browser.window
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import react.ChildrenBuilder
import react.Props
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.label
import react.dom.html.ReactHTML.option
import react.dom.html.ReactHTML.p
import react.dom.html.ReactHTML.select
import react.dom.html.ReactHTML.table
import react.dom.html.ReactHTML.tbody
import react.dom.html.ReactHTML.td
import react.dom.html.ReactHTML.th
import react.dom.html.ReactHTML.thead
import react.dom.html.ReactHTML.tr
import react.useLayoutEffectOnce
import react.useMemo
import react.useRef
import react.useState
import web.aria.AriaRole
import web.aria.region
import web.cssom.Border
import web.cssom.Color
import web.cssom.LineStyle
import web.cssom.OverflowWrap
import web.cssom.Padding
import web.cssom.Position
import web.cssom.TextAlign
import web.cssom.Width
import web.cssom.anywhere
import web.cssom.constants.auto
import web.cssom.constants.normal
import web.cssom.integer
import web.cssom.invoke
import web.cssom.left
import web.cssom.pct
import web.cssom.px
import web.cssom.solid
import web.cssom.sticky
import web.html.HTMLDivElement
import kotlin.time.Instant

data class AssignedPlayer(val id: PlayerId, val name: String)

data class PartnerSpin(val date: Instant, val groups: List<List<AssignedPlayer>>) {
    fun partnersOf(id: PlayerId) = groups.firstOrNull { group -> group.any { it.id == id } }
        ?.filterNot { it.id == id }
}

external interface PartnerHistoryProps : Props {
    var players: List<Player>
    var spins: List<PartnerSpin>
}

@ReactFunc
val PartnerHistory by nfc<PartnerHistoryProps> { (players, spins) ->
    val (limit, setLimit) = useState(10)
    val newestFirst = useMemo(spins) { spins.sortedByDescending(PartnerSpin::date).take(spinWindows.last()) }
    val labels = useMemo(players, newestFirst) { partnerLabels(players, newestFirst) }
    val panel = useRef<HTMLDivElement>(null)
    useLayoutEffectOnce {
        panel.current?.getBoundingClientRect()?.let { bounds ->
            if (bounds.left < 0 || bounds.right > window.innerWidth) {
                window.scrollBy(bounds.left - 12, 0.0)
            }
        }
    }
    div {
        ref = panel
        css {
            width = "min(720px, calc(100vw - 32px))".unsafeCast<Width>()
            marginTop = 8.px
            whiteSpace = normal
            backgroundColor = Color("#fffdf7")
            color = Color("#34214f")
            border = Border(2.px, LineStyle.solid, Color("#75429c"))
            borderRadius = 12.px
        }
        when {
            spins.isEmpty() -> p { +"No saved spins yet." }

            players.isEmpty() -> p { +"No active players." }

            else -> {
                historyHeader(limit, setLimit::invoke)
                partnerTable(players, newestFirst.take(limit), labels)
                p {
                    css { margin = 10.px }
                    +"Solo means assigned alone. No entry means the player wasn’t listed in that spin."
                }
            }
        }
    }
}

private val spinWindows = listOf(5, 10, 20)

private data class PartnerLabel(val name: String, val color: Color)

private fun partnerLabels(players: List<Player>, history: List<PartnerSpin>): Map<PlayerId, PartnerLabel> {
    val roster = players.map { AssignedPlayer(it.id, it.displayName) }
    val people = (roster + history.flatMap { it.groups.flatten() })
        .distinctBy { it.id }
        .sortedBy { it.id.value.toString() }
    val colors = scaleOrdinal().domain(people.map { it.id.value.toString() }.toTypedArray()).range(schemeCategory10)
    val names = people.groupBy { it.name }
    return people.associate { person ->
        val matches = names.getValue(person.name)
        val label = if (matches.size == 1) person.name else "${person.name} (${matches.indexOf(person) + 1})"
        person.id to PartnerLabel(label, Color(colors(person.id.value.toString()).unsafeCast<String>()))
    }
}

private fun ChildrenBuilder.historyHeader(limit: Int, setLimit: (Int) -> Unit) {
    div {
        css {
            backgroundColor = Color("#75429c")
            color = Color("white")
            padding = 10.px
            borderTopLeftRadius = 8.px
            borderTopRightRadius = 8.px
        }
        label {
            +"Assigned partners over the latest "
            select {
                ariaLabel = "Saved spins to show"
                value = limit.toString()
                onChange = { setLimit(it.target.value.toInt()) }
                spinWindows.forEach { count ->
                    option {
                        value = count.toString()
                        +"$count spins"
                    }
                }
            }
        }
    }
}

private fun ChildrenBuilder.partnerTable(players: List<Player>, spins: List<PartnerSpin>, labels: Map<PlayerId, PartnerLabel>) {
    div {
        css { padding = 8.px }
        +(if (spins.size == 1) "1 saved spin" else "${spins.size} saved spins · older spins to the right")
    }
    div {
        role = AriaRole.region
        ariaLabel = "Scrollable partner history"
        tabIndex = 0
        css {
            overflow = auto
            maxHeight = 480.px
        }
        table {
            ariaLabel = "Assigned partners by saved spin"
            css {
                width = 100.pct
                textAlign = TextAlign.left
                "th, td" {
                    padding = 8.px
                    minWidth = 124.px
                    maxWidth = 150.px
                    overflowWrap = OverflowWrap.anywhere
                    backgroundColor = Color("#f1edf8")
                }
                "th:nth-child(2), td:nth-child(2)" {
                    minWidth = 68.px
                    maxWidth = 68.px
                }
                "thead" {
                    position = Position.sticky
                    top = 0.px
                    zIndex = integer(1)
                }
                "th" { backgroundColor = Color("#dcd0ef") }
                "th:first-child" {
                    position = Position.sticky
                    left = 0.px
                    backgroundColor = Color("#b6ece0")
                }
            }
            spinHeadings(spins)
            tbody {
                players.forEach { player -> partnerRow(player, spins, labels) }
            }
        }
    }
}

private fun ChildrenBuilder.spinHeadings(spins: List<PartnerSpin>) {
    thead {
        tr {
            th {
                scope = "col"
                +"Active player"
            }
            th {
                scope = "col"
                +"Distinct partners"
            }
            spins.forEach { spin ->
                th {
                    scope = "col"
                    val local = spin.date.toLocalDateTime(TimeZoneContext.System.currentTimeZone())
                    +"${local.date} ${local.time.toString().substringBefore('.')}"
                }
            }
        }
    }
}

private fun ChildrenBuilder.partnerRow(player: Player, spins: List<PartnerSpin>, labels: Map<PlayerId, PartnerLabel>) {
    val assignments = spins.map { it.partnersOf(player.id) }
    tr {
        th {
            scope = "row"
            partnerName(labels.getValue(player.id))
        }
        td { +assignments.filterNotNull().flatten().distinctBy { it.id }.size.toString() }
        assignments.forEach { partners ->
            td {
                when {
                    partners == null -> +"No entry"
                    partners.isEmpty() -> +"Solo"
                    else -> partners.forEach { partnerName(labels.getValue(it.id)) }
                }
            }
        }
    }
}

private fun ChildrenBuilder.partnerName(label: PartnerLabel) {
    div {
        css {
            borderLeft = Border(5.px, LineStyle.solid, label.color)
            backgroundColor = Color("white")
            padding = Padding(4.px, 6.px)
            margin = 2.px
            borderRadius = 4.px
        }
        +label.name
    }
}
