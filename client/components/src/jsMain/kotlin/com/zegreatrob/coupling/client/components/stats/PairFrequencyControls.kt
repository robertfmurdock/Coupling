package com.zegreatrob.coupling.client.components.stats

import com.zegreatrob.coupling.client.components.contribution.contributionContentBackgroundColor
import com.zegreatrob.coupling.client.components.graphing.ContributionWindow
import com.zegreatrob.coupling.model.Contribution
import com.zegreatrob.coupling.model.ContributionReport
import com.zegreatrob.coupling.model.element
import com.zegreatrob.coupling.model.elements
import com.zegreatrob.coupling.model.pairassignmentdocument.CouplingPair
import com.zegreatrob.coupling.model.pairassignmentdocument.matchesParticipantEmails
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import emotion.react.css
import js.objects.unsafeJso
import react.Fragment
import react.Props
import react.ReactNode
import react.create
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.input
import react.useEffect
import react.useState
import web.cssom.AlignItems
import web.cssom.Color
import web.cssom.Display
import web.cssom.WhiteSpace
import web.cssom.Width
import web.cssom.block
import web.cssom.center
import web.cssom.inlineBlock
import web.cssom.inlineFlex
import web.cssom.invoke
import web.cssom.nowrap
import web.cssom.pct
import web.cssom.px
import web.html.InputType
import web.html.checkbox

external interface PairFrequencyControlsProps : Props {
    var pairsContributions: List<Pair<CouplingPair, ContributionReport>>
    var children: (VisualizationContext) -> ReactNode
    var window: ContributionWindow
    var setWindow: (ContributionWindow) -> Unit
    var omittedContributions: List<Contribution>?
}

enum class Visualization {
    AllContributionsLineOverTime,
    PairContributionsLineOverTime,
    PairFrequencyHeatmap,
    PairEaseHeatmap,
    MedianCycleTimeBarChart,
    CycleTimeBoxPlot,
    StoryContributionsOverTime,
    StoryContributionsPercentOverTime,
    StoryEaseGraph,
    PairEaseLineOverTime,
    AllEaseLineOverTime,
    ContributionParticipation,
    ;

    val displayLabel: String
        get() = if (this == ContributionParticipation) "Contribution participation" else name
}

enum class FakeDataStyle {
    RandomPairs,
    RandomPairsWithRandomSolos,
    StrongPairingTeam,
}

data class VisualizationContext(
    val visualization: Visualization,
    val data: List<Pair<CouplingPair, ContributionReport>>,
    val omittedContributions: List<Contribution> = emptyList(),
    val pairCoverageLimited: Boolean = false,
)

@ReactFunc
val PairFrequencyControls by nfc<PairFrequencyControlsProps> { props ->
    val (pairsContributions, view, selectedWindow, setWindow) = props
    val (fakeStyle, setFakeStyle) = useState<FakeDataStyle?>(null)
    val (visualization, setVisualization) = useState(Visualization.PairFrequencyHeatmap)
    val (selectedPairs, setSelectedPairs) = useState(emptyList<CouplingPair>())
    val (selectedLabelFilter, setSelectedLabelFilter) = useState<String?>(null)
    val (fakeContributions, setFakeContributions) = useState<List<Pair<CouplingPair, ContributionReport>>>(emptyList())
    useEffect(fakeStyle) {
        if (fakeStyle != null) {
            setFakeContributions(generateFakeContributions(pairsContributions, selectedWindow, fakeStyle))
        }
    }
    val allPairContributions: List<Pair<CouplingPair, ContributionReport>> = if (fakeStyle != null) {
        fakeContributions
    } else {
        pairsContributions
    }

    val showParticipation = visualization == Visualization.ContributionParticipation
    val responsiveStory = visualization in setOf(
        Visualization.StoryContributionsOverTime,
        Visualization.StoryContributionsPercentOverTime,
        Visualization.StoryEaseGraph,
    )
    val omissions = if (showParticipation && fakeStyle == null) props.omittedContributions.orEmpty() else emptyList()
    val allLabels = allPairContributions.flatMap { it.second.contributions.elements }
        .plus(omissions).mapNotNull(Contribution::label).toSet()
    val availablePairs = allPairContributions.toMap().filter { (pair, report) ->
        report.contributions.isNotEmpty() ||
            omissions.any { pair.matchesParticipantEmails(it.participantEmails) }
    }.keys.toList()
    val allPairsSelected = availablePairs.all { it in selectedPairs }
    val filteredOmissions = omissions.filter { record ->
        (selectedLabelFilter == null || record.label == selectedLabelFilter) &&
            if (record.participantEmails.isEmpty()) {
                allPairsSelected
            } else {
                selectedPairs.any { it.matchesParticipantEmails(record.participantEmails) }
            }
    }
    val filteredData = allPairContributions.applyFilters(
        selectedPairs,
        selectedLabelFilter,
    )
    div {
        css {
            if (!showParticipation && !responsiveStory) whiteSpace = WhiteSpace.nowrap
        }
        div {
            css {
                display = Display.inlineFlex
                marginLeft = 20.px
                "@media (max-width: 960px)" {
                    display = Display.block
                    marginLeft = 0.px
                    width = "min(600px, calc(100vw - 120px))".unsafeCast<Width>()
                }
            }
            div {
                css { display = Display.inlineBlock }
                PairSelector(
                    pairs = availablePairs,
                    selectedPairs = selectedPairs,
                    onSelectionChange = setSelectedPairs::invoke,
                )
            }
            div {
                div {
                    ContributionControlPanelFrame {
                        stackAtNarrowWidths = true
                        div {
                            EnumSelector(
                                default = selectedWindow,
                                onChange = setWindow,
                                label = ReactNode("Time Window"),
                                backgroundColor = contributionContentBackgroundColor,
                            )
                        }
                        div {
                            EnumSelector(
                                default = visualization,
                                entries = Visualization.entries,
                                valueOf = { label -> Visualization.entries.first { it.displayLabel == label } },
                                enumName = Visualization::displayLabel,
                                onChange = setVisualization::invoke,
                                label = ReactNode("Visualization Style"),
                                backgroundColor = contributionContentBackgroundColor,
                            )
                        }
                        ContributionLabelFilter(
                            allLabels,
                            selectedLabelFilter,
                            setSelectedLabelFilter::invoke,
                        )
                        div {
                            div {
                                EnumSelector(
                                    backgroundColor = contributionContentBackgroundColor,
                                    label = Fragment.create {
                                        div {
                                            css {
                                                display = Display.inlineFlex
                                                alignItems = AlignItems.center
                                            }
                                            +"Fake the data"
                                            input {
                                                type = InputType.checkbox
                                                value = fakeStyle != null
                                                onChange = {
                                                    setFakeStyle(if (it.target.checked) FakeDataStyle.RandomPairs else null)
                                                }
                                            }
                                        }
                                    },
                                    default = FakeDataStyle.RandomPairs,
                                    onChange = setFakeStyle::invoke,
                                    selectProps = unsafeJso {
                                        disabled = fakeStyle == null
                                    },
                                )
                            }
                        }
                    }
                }
                div {
                    css {
                        display = Display.inlineBlock
                        backgroundColor = Color("white")
                        if (showParticipation || responsiveStory) {
                            width = 600.px
                            maxWidth = 100.pct
                            if (responsiveStory) {
                                height = 600.px
                                borderRadius = 150.px
                            } else {
                                borderRadius = 24.px
                            }
                        } else {
                            width = 600.px
                            height = 600.px
                            borderRadius = 150.px
                        }
                    }
                    +view(
                        VisualizationContext(
                            visualization,
                            filteredData,
                            filteredOmissions,
                            pairCoverageLimited = showParticipation && fakeStyle == null && !allPairsSelected,
                        ),
                    )
                }
            }
        }
    }
}

private fun List<Pair<CouplingPair, ContributionReport>>.applyFilters(
    selectedPairs: List<CouplingPair>,
    selectedLabelFilter: String?,
): List<Pair<CouplingPair, ContributionReport>> {
    val transforms = if (selectedLabelFilter != null) {
        listOf(selectedLabelTransform(selectedLabelFilter))
    } else {
        emptyList()
    }

    return transforms.fold(filter { selectedPairs.contains(it.first) }) { list, transform ->
        list.map(transform)
    }
}

private fun selectedLabelTransform(selectedLabelFilter: String) = { (pair, report): Pair<CouplingPair, ContributionReport> ->
    pair to report.run {
        copy(contributions = contributions.filter { it.element.label == selectedLabelFilter })
    }
}
