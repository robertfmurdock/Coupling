package com.zegreatrob.coupling.client.components.contribution

import com.zegreatrob.coupling.client.components.graphing.external.recharts.Bar
import com.zegreatrob.coupling.client.components.graphing.external.recharts.BarChart
import com.zegreatrob.coupling.client.components.graphing.external.recharts.LinePoint
import com.zegreatrob.coupling.client.components.graphing.external.recharts.ResponsiveContainer
import com.zegreatrob.coupling.client.components.graphing.external.recharts.Tooltip
import com.zegreatrob.coupling.client.components.graphing.external.recharts.XAxis
import com.zegreatrob.coupling.client.components.graphing.external.recharts.YAxis
import com.zegreatrob.coupling.model.Contribution
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import emotion.react.css
import js.numbers.toFixed
import js.objects.recordOf
import react.ChildrenBuilder
import react.Key
import react.Props
import react.ReactNode
import react.dom.html.ReactHTML.caption
import react.dom.html.ReactHTML.details
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.h2
import react.dom.html.ReactHTML.label
import react.dom.html.ReactHTML.li
import react.dom.html.ReactHTML.option
import react.dom.html.ReactHTML.p
import react.dom.html.ReactHTML.select
import react.dom.html.ReactHTML.span
import react.dom.html.ReactHTML.summary
import react.dom.html.ReactHTML.table
import react.dom.html.ReactHTML.tbody
import react.dom.html.ReactHTML.td
import react.dom.html.ReactHTML.th
import react.dom.html.ReactHTML.thead
import react.dom.html.ReactHTML.tr
import react.dom.html.ReactHTML.ul
import react.useMemo
import react.useState
import web.aria.AriaRole
import web.aria.region
import web.cssom.Auto
import web.cssom.Border
import web.cssom.BorderCollapse
import web.cssom.Color
import web.cssom.Display
import web.cssom.LineStyle
import web.cssom.OverflowWrap
import web.cssom.Position
import web.cssom.TextAlign
import web.cssom.VerticalAlign
import web.cssom.WhiteSpace
import web.cssom.integer
import web.cssom.invoke
import web.cssom.pct
import web.cssom.px
import web.cssom.rem

external interface ContributionParticipationViewProps : Props {
    var contributions: List<Contribution>
    var players: List<Player>
    var pairCoverageLimited: Boolean?
}

private enum class ParticipationMode(val label: String) {
    Count("Recorded participations"),
    Share("Share of recorded participations"),
    ;

    fun value(day: ParticipationDay, series: ParticipationSeries): Double? = when (this) {
        Count -> day.count(series).toDouble()
        Share -> day.share(series)
    }

    fun format(value: Double): String = when (this) {
        Count -> value.toInt().toString()
        Share -> value.toFixed(2).trimEnd('0').trimEnd('.') + "%"
    }
}

@ReactFunc
val ContributionParticipationView by nfc<ContributionParticipationViewProps> { (contributions, players, pairCoverageLimited) ->
    val history = useMemo(contributions, players) { participationOverTime(contributions, players) }
    val (mode, setMode) = useState(ParticipationMode.Count)
    div {
        css {
            padding = 16.px
            overflowWrap = OverflowWrap.anywhere
        }
        h2 { +"Contribution participation" }
        p {
            +(
                "Each person counts once per shared contribution. Percentages use the day’s total participations. " +
                    "Days use your browser’s time zone."
                )
        }
        label {
            +"Display as "
            select {
                value = mode.name
                onChange = { setMode(ParticipationMode.valueOf(it.target.value)) }
                option {
                    value = ParticipationMode.Count.name
                    +"Count"
                }
                option {
                    value = ParticipationMode.Share.name
                    +"Percentage"
                }
            }
        }
        if (history.missingDates > 0) {
            p { +"Records without a contribution date omitted: ${history.missingDates}." }
        }
        if (pairCoverageLimited == true) {
            p { +"Select all pairs to see how many records had no participants." }
        } else if (history.missingParticipants > 0) {
            p { +"Records without participants omitted: ${history.missingParticipants}." }
        }
        if (history.days.isEmpty()) {
            p { +"No dated participations for these filters." }
        } else {
            participationChart(history, mode)
            participationLegend(history.participants)
            details {
                summary { +"Daily participation values" }
                participationTable(history, mode)
            }
        }
    }
}

private fun ChildrenBuilder.participationChart(history: ParticipationHistory, mode: ParticipationMode) {
    val points = history.days.map { day ->
        recordOf<String, Any?>("date" to day.date.toString()).also { record ->
            history.participants.forEach { participant ->
                record[participant.id] = mode.value(day, participant)
            }
        }.unsafeCast<LinePoint>()
    }.toTypedArray()
    p { +(if (mode == ParticipationMode.Share) "${mode.label} (%)" else mode.label) }
    div {
        ariaHidden = true
        css {
            width = 100.pct
            height = 300.px
        }
        ResponsiveContainer {
            width = "100%"
            height = "100%"
            BarChart {
                data = points
                accessibilityLayer = false
                XAxis {
                    dataKey = "date"
                    fontSize = 12
                }
                YAxis {
                    className = "participation-axis"
                    type = "number"
                    allowDecimals = false
                    if (mode == ParticipationMode.Share) domain = arrayOf(0, 100)
                }
                Tooltip {
                    formatter = { value, _ -> ReactNode((value as? Double)?.let(mode::format) ?: "") }
                }
                history.participants.forEach { participant ->
                    Bar {
                        className = "participation-series"
                        key = Key(participant.id)
                        dataKey = participant.id
                        name = participant.label
                        stackId = "participation"
                        isAnimationActive = false
                        fill = participant.color()
                    }
                }
            }
        }
    }
}

private fun ChildrenBuilder.participationLegend(participants: List<ParticipationSeries>) {
    ul {
        ariaLabel = "Participant legend"
        css {
            paddingLeft = 0.px
            "li" {
                display = Display.inlineBlock
                marginRight = 12.px
            }
        }
        participants.forEach { participant ->
            li {
                key = Key(participant.id)
                span {
                    ariaHidden = true
                    css {
                        display = Display.inlineBlock
                        width = 12.px
                        height = 12.px
                        marginRight = 5.px
                        verticalAlign = VerticalAlign.middle
                        backgroundColor = participant.color()
                    }
                }
                +participant.label
            }
        }
    }
}

private fun ChildrenBuilder.participationTable(history: ParticipationHistory, mode: ParticipationMode) {
    div {
        role = AriaRole.region
        ariaLabel = "Scrollable daily participation values"
        tabIndex = 0
        css {
            overflow = Auto.auto
            maxHeight = 420.px
        }
        table {
            css {
                width = 100.pct
                borderCollapse = BorderCollapse.collapse
                "th, td" {
                    padding = 6.px
                    borderBottom = Border(1.px, LineStyle.solid, Color("#ded7cd"))
                    textAlign = TextAlign.left
                }
                "thead" {
                    position = Position.sticky
                    top = 0.px
                    zIndex = integer(1)
                    backgroundColor = Color("#fff4e5")
                }
                "th[scope='col']:not(:first-child)" { minWidth = 10.rem }
                "tbody th, tbody td" { whiteSpace = WhiteSpace.nowrap }
                "tbody th" {
                    position = Position.sticky
                    left = 0.px
                    backgroundColor = Color("white")
                }
            }
            caption {
                css { textAlign = TextAlign.left }
                +mode.label
            }
            thead {
                tr {
                    th {
                        scope = "col"
                        +"Date"
                    }
                    history.participants.forEach { participant ->
                        th {
                            key = Key(participant.id)
                            scope = "col"
                            +participant.label
                        }
                    }
                }
            }
            tbody {
                history.days.forEach { day ->
                    tr {
                        key = Key(day.date.toString())
                        th {
                            scope = "row"
                            +day.date.toString()
                        }
                        history.participants.forEach { participant ->
                            td {
                                key = Key(participant.id)
                                +(mode.value(day, participant)?.let(mode::format) ?: "—")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun ParticipationSeries.color(): Color = Color("hsl(${id.hashCode().toUInt() % 360u} 60% 43%)")
