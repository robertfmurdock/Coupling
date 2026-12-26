package com.zegreatrob.coupling.client.demo

import com.zegreatrob.coupling.client.components.CouplingImages
import com.zegreatrob.coupling.client.components.FrameRunner
import com.zegreatrob.coupling.client.components.useAnimationsDisabled
import com.zegreatrob.coupling.client.demo.LoadingAnimationState.Companion.timed
import com.zegreatrob.coupling.client.pairassignments.loadingDancers
import react.FC
import react.Props
import react.create
import react.dom.html.ReactHTML.button
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.progress
import react.useLayoutEffect
import react.useMemo
import react.useRef
import react.useState
import web.aria.AriaRole
import web.cssom.ClassName
import web.cssom.deg
import web.cssom.px

external interface WidgetDanceProps : Props {
    var loading: Boolean
}

internal val WidgetDance = FC<WidgetDanceProps> { props ->
    val loading = useRef(props.loading)
    useLayoutEffect(props.loading) { loading.current = props.loading }
    val dancers = useMemo { loadingDancers(CouplingImages.images.robPng, CouplingImages.images.autumnPng) }
    val reduced = useAnimationsDisabled()
    var paused by useState(false)
    div {
        if (!props.loading) className = ClassName(if (paused) "party-access paused" else "party-access")
        div {
            if (!props.loading) className = ClassName("party-dancers shared-dance")
            ariaHidden = true
            if (reduced) {
                LoadingPageFrame(if (props.loading) LoadingAnimationState.Initial else landed, dancers)
            } else {
                FrameRunner(
                    sequence = widgetFrames { loading.current == true },
                    speed = 1.0,
                    paused = paused,
                    child = { frame ->
                        div.create {
                            if (frame == impact) className = ClassName("impact")
                            LoadingPageFrame(frame, dancers)
                        }
                    },
                )
            }
        }
        if (props.loading) {
            progress { ariaLabel = "Loading page" }
        } else {
            div {
                role = "status".unsafeCast<AriaRole>()
                +"Pairs unavailable"
            }
            if (!reduced) {
                button {
                    onClick = { paused = !paused }
                    +if (paused) "Resume motion" else "Pause motion"
                }
            }
        }
    }
}

private fun widgetFrames(loading: () -> Boolean) = sequence {
    do {
        yieldAll(LoadingAnimationState.turn)
    } while (loading())
    repeat(2) { yieldAll(LoadingAnimationState.turn) }
    yield(Pose(-14, 3, -7, 14, 3, 7) to 100)
    yield(impact to 120)
    yield(Pose(-28, -24, -24, 21, -31, 20) to 190)
    yield(Pose(-49, -4, -33, -9, 4, 30) to 180)
    yield(Pose(-43, -8, -30, 6, -3, 29) to 100)
    yield(Pose(-91, 15, -44, 0, 4, 27) to 150)
    yield(Pose(-82, 9, -42, -6, 2, 25) to 90)
    yield(landed to 150)
    while (true) {
        yield(twitch to 1800)
        yield(landed to 100)
        yield(twitch to 150)
        yield(landed to 150)
        yield(twitch to 3400)
        yield(landed to 200)
        yield(landed to 2400)
    }
}.timed()

private class Pose(robTilt: Int, robTop: Int, robLeft: Int, autumnTilt: Int, autumnTop: Int, autumnLeft: Int) :
    LoadingAnimationState(
        LoadingAnimationStateData(robTilt.deg, robTop.px, robLeft.px, autumnTilt.deg, autumnTop.px, false, autumnLeft.px),
    )

private val impact = Pose(0, 0, 9, 0, 0, -9)
private val landed = Pose(-90, 15, -43, -6, 2, 25)
private val twitch = Pose(-85, 11, -43, -6, 2, 25)
