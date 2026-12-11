package com.zegreatrob.coupling.client.components.contribution

import com.zegreatrob.coupling.client.components.graphing.ContributionWindow
import com.zegreatrob.coupling.client.components.graphing.external.d3.scale.chromatic.schemeCategory10
import com.zegreatrob.coupling.client.components.graphing.external.d3.scale.chromatic.schemePaired
import com.zegreatrob.coupling.client.components.graphing.external.d3.scale.scaleOrdinal
import com.zegreatrob.coupling.client.components.graphing.external.d3.scale.scaleTime
import com.zegreatrob.coupling.client.components.graphing.external.d3.timeformat.timeFormat
import com.zegreatrob.coupling.client.components.graphing.external.recharts.Area
import com.zegreatrob.coupling.client.components.graphing.external.recharts.Bar
import com.zegreatrob.coupling.client.components.graphing.external.recharts.ComposedChart
import com.zegreatrob.coupling.client.components.graphing.external.recharts.Legend
import com.zegreatrob.coupling.client.components.graphing.external.recharts.LinePoint
import com.zegreatrob.coupling.client.components.graphing.external.recharts.ResponsiveContainer
import com.zegreatrob.coupling.client.components.graphing.external.recharts.Tooltip
import com.zegreatrob.coupling.client.components.graphing.external.recharts.XAxis
import com.zegreatrob.coupling.client.components.graphing.external.recharts.YAxis
import com.zegreatrob.coupling.client.components.graphing.scaledTimeFormat
import com.zegreatrob.coupling.model.Contribution
import com.zegreatrob.coupling.model.distinctStoryIds
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import emotion.react.css
import js.date.Date
import js.numbers.toPrecision
import js.objects.Object
import js.objects.recordOf
import js.objects.unsafeJso
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import react.Key
import react.Props
import react.ReactNode
import react.create
import react.dom.html.ReactHTML.div
import react.unaryPlus
import web.cssom.WhiteSpace
import web.cssom.pct
import kotlin.math.max
import kotlin.time.toJSDate

external interface StoryContributionGraphProps : Props {
    var data: List<Contribution>
    var window: ContributionWindow
    var byPercent: Boolean
    var useStoryIds: Boolean
    var storyColorDomain: List<String>
}

@ReactFunc
val StoryContributionGraph by nfc<StoryContributionGraphProps> { props ->
    val (data, window, byPercent) = props
    val contributionsByDate = data.groupBy(contributionsByDate)
    val points = contributionsByDate.mapNotNull { group ->
        val date = group.key ?: return@mapNotNull null
        dateContributionCountByStory(date, group.value, byPercent, props.useStoryIds)
    }.sortedBy { it.x.unsafeCast<Double>() }.toTypedArray()

    val entries = contributionsByDate.entries
    val mapNotNull = entries.mapNotNull { Pair(it.key ?: return@mapNotNull null, it.value) }
    val sortedContributionsByDate =
        mapNotNull
            .sortedWith { l, r -> l.first.compareTo(r.first) }

    val stories = (
        if (props.useStoryIds) {
            sortedContributionsByDate.flatMap { it.second }.flatMap { it.distinctStoryIds() }.distinct()
        } else {
            points.flatMap { Object.keys(it).toList() }.distinct() - "x"
        }
        )
        .sortedWith { a, b -> preferLargerRangeWithEarlierTimes(sortedContributionsByDate, a, b, props.useStoryIds) }
    val xMinMillis = points.minOfOrNull { it.x.unsafeCast<Double>() }
    val xMaxMillis = points.maxOfOrNull { it.x.unsafeCast<Double>() }
    div {
        css {
            width = 100.pct
            height = 100.pct
        }
        asDynamic()["data-testid"] = "contribution-graph"
        if (points.isEmpty() || xMinMillis == null || xMaxMillis == null) {
            return@div
        } else {
            val timeScale = scaleTime().domain(arrayOf(xMinMillis, xMaxMillis)).nice()
            val timeFormatter = timeFormat(scaledTimeFormat(xMinMillis, xMaxMillis))
            val myColor = if (props.useStoryIds) {
                scaleOrdinal().domain(props.storyColorDomain.toTypedArray()).range(schemeCategory10)
            } else {
                scaleOrdinal().domain(stories.toTypedArray()).range(schemePaired)
            }
            ResponsiveContainer {
                width = "100%"
                height = "100%"
                ComposedChart {
                    this.data = points
                    XAxis {
                        dataKey = "x"
                        domain = timeScale.domain().map(Date::valueOf).toTypedArray()
                        ticks = timeScale.ticks(5).map(Date::valueOf).toTypedArray()
                        tickFormatter = timeFormatter
                        fontSize = 12
                    }
                    YAxis {
                        type = "number"
                    }
                    Tooltip {
                        labelFormatter = { ReactNode(timeFormatter(it)) }
                        formatter = { value, _ -> ReactNode(value.unsafeCast<Double>().toPrecision(3)) }
                        content = { props ->
                            Tooltip.create {
                                +props
                                content = null
                                payload = props.payload?.filterIndexed { index, _ -> index % 2 == 0 }?.toTypedArray()
                            }
                        }
                    }
                    Legend {
                        width = "90%"
                        height = "7%"
                        wrapperStyle = unsafeJso { whiteSpace = WhiteSpace.preWrap }
                        content = { props ->
                            Legend.create {
                                +props
                                content = null
                                payload = props.payload?.filterIndexed { index, _ -> index % 2 == 0 }?.toTypedArray()
                            }
                        }
                    }
                    stories.forEach { story ->
                        val color = myColor(story)
                        Area {
                            key = Key("$story-area")
                            type = "monotone"
                            dataKey = if (props.useStoryIds) "story:$story" else story
                            if (props.useStoryIds) name = story
                            stackId = "2"
                            stroke = color
                            fill = color
                        }
                        Bar {
                            key = Key("$story-bar")
                            type = "monotone"
                            if (!byPercent) {
                                barSize = 2
                            }
                            dataKey = if (props.useStoryIds) "story:$story" else story
                            if (props.useStoryIds) {
                                name = story
                                legendType = "none"
                            }
                            stackId = "1"
                            stroke = color
                            fill = color
                        }
                    }
                }
            }
        }
    }
}

private fun preferLargerRangeWithEarlierTimes(
    sortedContributionsByDate: List<Pair<LocalDate, List<Contribution>>>,
    a: JsString,
    b: JsString,
    useStoryIds: Boolean,
): Int {
    val (minA, maxA) = contiguousRange(sortedContributionsByDate, a, useStoryIds)
    val (minB, maxB) = contiguousRange(sortedContributionsByDate, b, useStoryIds)
    return if (minA.compareTo(minB) != 0) {
        minA.compareTo(minB)
    } else if (maxA.compareTo(maxB) != 0) {
        maxB.compareTo(maxA)
    } else {
        (maxA - minA) - (maxB - minB)
    }
}

private fun contiguousRange(
    sortedContributionsByDate: List<Pair<LocalDate, List<Contribution>>>,
    story: JsString,
    useStoryIds: Boolean,
): Pair<Int, Int> {
    val minIndex =
        sortedContributionsByDate.indexOfFirst {
            it.second.any { contribution ->
                if (useStoryIds) {
                    story in contribution.distinctStoryIds()
                } else {
                    contribution.story == story || contribution.story?.contains(story) == true
                }
            }
        }
    val maxIndex = sortedContributionsByDate.subList(minIndex + 1, sortedContributionsByDate.size)
        .indexOfFirst {
            it.second.all { contribution ->
                if (useStoryIds) {
                    story !in contribution.distinctStoryIds()
                } else {
                    contribution.story != story && contribution.story?.contains(story) == false
                }
            }
        }
    return Pair(minIndex, max(minIndex, if (maxIndex < 0) sortedContributionsByDate.size else maxIndex + minIndex))
}

internal fun dateContributionCountByStory(
    date: LocalDate,
    dateContributions: List<Contribution>,
    byPercent: Boolean,
    useStoryIds: Boolean,
): LinePoint = Object.assign(
    LinePoint(
        x = date.atTime(0, 0).toInstant(TimeZone.currentSystemDefault()).toJSDate().getTime(),
        y = 0.0,
    ),
    (
        if (useStoryIds) {
            dateContributions.map { it.distinctStoryIds() to 1 }
        } else {
            dateContributions.groupBy(Contribution::story).map { (story, contributions) ->
                (story?.allDistinctStories() ?: emptyList()) to contributions.size
            }
        }
        )
        .fold(recordOf<String, Double>()) { record, (stories, count) ->
            if (stories.isEmpty()) {
                record
            } else {
                stories.forEach { storyName ->
                    val key = if (useStoryIds) "story:$storyName" else storyName
                    val previousEntries = record[key].unsafeCast<Double?>() ?: 0.0
                    val total = previousEntries + (count.toDouble() / stories.size)
                    record[key] = total
                }
                record
            }
        }.also { record ->
            if (byPercent) {
                val stories = Object.keys(record)
                val total = stories.sumOf { key: String -> record[key].unsafeCast<Double>() }
                stories.forEach { key -> record[key] = record[key].unsafeCast<Double>() / total }
            }
        },
)

private fun String.allDistinctStories(): List<String> = split(",").map { it.trim() }
