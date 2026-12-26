package com.zegreatrob.coupling.client.components

import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import kotlinx.browser.window
import kotlinx.coroutines.suspendCancellableCoroutine
import react.Props
import react.ReactNode
import react.useEffect
import react.useState
import kotlin.coroutines.resume
import kotlin.math.round
import kotlin.math.roundToInt

data class Frame<out T>(val data: T, val delay: Int)

external interface FrameRunnerProps<S> : Props {
    var sequence: Sequence<Frame<S>>
    var speed: Double
    var child: (value: S) -> ReactNode
    var paused: Boolean?
}

@ReactFunc
val FrameRunner by nfc<FrameRunnerProps<Any>> { props ->
    val (sequence, speed, children: (Any) -> ReactNode) = props
    val (playback) = useState { Playback(sequence.iterator()) }
    var state by useState { playback.initial }

    useEffect(props.paused) {
        if (props.paused != true) playback.play(speed) { state = it }
    }
    +children(state)
}

private class Playback<T>(private val frames: Iterator<Frame<T>>) {
    val initial = frames.next().data
    private var next = frames.nextOrNull()
    private var played = 0.0

    suspend fun play(speed: Double, paint: (T) -> Unit) {
        val start = window.performance.now() - played
        fun elapsed() = window.performance.now() - start
        fun Frame<*>.dueAt() = round(delay / speed)

        try {
            while (true) {
                var current = next ?: break
                waitForFrame((current.dueAt() - elapsed()).roundToInt().coerceAtLeast(0))
                val now = elapsed()
                next = frames.nextOrNull()
                // Keep on-time ties in sequence order. Only skip frames whose deadline has passed.
                while (current.dueAt() < now) {
                    val following = next ?: break
                    if (following.dueAt() > now) break
                    current = following
                    next = frames.nextOrNull()
                }
                paint(current.data)
            }
        } finally {
            played = elapsed()
        }
    }
}

private fun <T> Iterator<T>.nextOrNull(): T? = if (hasNext()) next() else null

private suspend fun waitForFrame(delay: Int) = suspendCancellableCoroutine { continuation ->
    val timer = window.setTimeout({ continuation.resume(Unit) }, delay)
    continuation.invokeOnCancellation { window.clearTimeout(timer) }
}
