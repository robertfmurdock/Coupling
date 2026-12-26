package com.zegreatrob.coupling.client.components.stats

import com.zegreatrob.coupling.action.stats.PairReport
import com.zegreatrob.coupling.action.timeSincePairSort
import com.zegreatrob.coupling.client.components.ConfigHeader
import com.zegreatrob.coupling.client.components.CouplingButton
import com.zegreatrob.coupling.client.components.PageFrame
import com.zegreatrob.coupling.client.components.graphing.CouplingResponsiveLineProps
import com.zegreatrob.coupling.client.components.graphing.external.nivo.NivoLineData
import com.zegreatrob.coupling.client.components.graphing.external.nivo.NivoPoint
import com.zegreatrob.coupling.model.PlayerPair
import com.zegreatrob.coupling.model.element
import com.zegreatrob.coupling.model.elements
import com.zegreatrob.coupling.model.pairassignmentdocument.CouplingPair
import com.zegreatrob.coupling.model.pairassignmentdocument.NeverPaired
import com.zegreatrob.coupling.model.pairassignmentdocument.TimeResultValue
import com.zegreatrob.coupling.model.pairassignmentdocument.toCouplingPair
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.player.Player
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import emotion.react.css
import react.FC
import react.Props
import react.dom.html.ReactHTML.div
import react.useState
import web.cssom.Color
import web.cssom.Display
import web.cssom.VerticalAlign
import web.cssom.WhiteSpace
import web.cssom.inlineBlock
import web.cssom.inlineFlex
import web.cssom.nowrap
import web.cssom.number
import web.cssom.px
import web.cssom.top
import kotlin.time.Duration
import kotlin.time.toJSDate

external interface PartyStatisticsProps : Props {
    var party: PartyDetails
    var players: List<Player>
    var pairs: List<PlayerPair>
    var spinsUntilFullRotation: Int

    @Suppress("INLINE_CLASS_IN_EXTERNAL_DECLARATION_WARNING")
    var medianSpinDuration: Duration?
    var chartComponent: FC<CouplingResponsiveLineProps>?
    var savedSpinCount: Int?
    var partnerHistory: List<PartnerSpin>?
}

@ReactFunc
val PartyStatistics by nfc<PartyStatisticsProps> { props ->
    val (party, players, pairs, spinsUntilFullRotation, medianSpinDuration, chartComponent) = props
    div {
        PageFrame(borderColor = Color("#e8e8e8"), backgroundColor = Color("#dcd9d9")) {
            ConfigHeader {
                this.party = party
                +"Statistics"
            }
            PartyStatisticsContent(
                spinsUntilFullRotation,
                players,
                medianSpinDuration,
                pairs,
                chartComponent,
                props.savedSpinCount,
                props.partnerHistory,
            )
        }
    }
}

external interface PartyStatisticsContentProps : Props {
    var spinsUntilFullRotation: Int
    var players: List<Player>

    @Suppress("INLINE_CLASS_IN_EXTERNAL_DECLARATION_WARNING")
    var medianSpinDuration: Duration?
    var pairs: List<PlayerPair>
    var chartComponent: FC<CouplingResponsiveLineProps>?
    var savedSpinCount: Int?
    var partnerHistory: List<PartnerSpin>?
}

@ReactFunc
val PartyStatisticsContent by nfc<PartyStatisticsContentProps> { props ->
    val (spinsUntilFullRotation, players, medianSpinDuration, pairs) = props

    var view by useState(StatisticsView.Heatmap)

    div {
        css {
            whiteSpace = WhiteSpace.nowrap
            display = Display.inlineFlex
        }
        div {
            css {
                display = Display.inlineBlock
                verticalAlign = VerticalAlign.top
                flexGrow = number(0.0)
            }
            div {
                TeamStatistics(
                    spinsUntilFullRotation = spinsUntilFullRotation,
                    activePlayerCount = players.size,
                    medianSpinDuration = medianSpinDuration,
                )
            }
            PairReportTable(pairs.pairReports())
        }
        div {
            css {
                display = Display.inlineBlock
                marginLeft = 20.px
            }
            div {
                CouplingButton {
                    onClick = { view = StatisticsView.Heatmap }
                    +"Heatmap"
                }
                CouplingButton {
                    onClick = { view = StatisticsView.RecentPairing }
                    +"Recent Pairing"
                }
                if (props.partnerHistory != null) {
                    CouplingButton {
                        onClick = { view = StatisticsView.PartnerHistory }
                        +"Partner history"
                    }
                }
            }

            when (view) {
                StatisticsView.PartnerHistory -> props.partnerHistory?.let { PartnerHistory(players, it) }

                StatisticsView.RecentPairing -> div {
                    css {
                        width = 600.px
                        height = 600.px
                        backgroundColor = Color("white")
                    }
                    props.chartComponent?.invoke {
                        data = props.pairs.nivoPairHeatLineData()
                        legend = "Recent Pair Count"
                    }
                }

                StatisticsView.Heatmap -> {
                    PlayerHeatmap(players, pairingHeatmapCells(players, pairs, spinsUntilFullRotation, props.savedSpinCount))
                    PairingHeatmapBaseline(players, pairs, spinsUntilFullRotation, props.savedSpinCount)
                }
            }
        }
    }
}

private enum class StatisticsView { Heatmap, RecentPairing, PartnerHistory }

private fun List<PlayerPair>.nivoPairHeatLineData() = filter { it.players.size == 2 }
    .map {
        NivoLineData(
            id = it.players.joinToString("-") { record -> record.element.name },
            data = it.pairAssignmentHistory
                .map { pairAssignment ->
                    NivoPoint(
                        x = pairAssignment.date.toJSDate(),
                        y = pairAssignment.recentTimesPaired ?: 0,
                    )
                }
                .toTypedArray(),
        )
    }.filter { it.data.isNotEmpty() }
    .toTypedArray()

private fun List<PlayerPair>.pairReports() = map { it.players.elements.toCouplingPair() to it.spinsSinceLastPaired }
    .mapNotNull { (pair, spins) ->
        (pair as? CouplingPair.Double)?.let {
            PairReport(
                pair = it,
                timeSinceLastPair = spins?.let(::TimeResultValue) ?: NeverPaired,
            )
        }
    }
    .sortedByDescending(::timeSincePairSort)
