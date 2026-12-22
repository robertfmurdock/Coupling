package com.zegreatrob.coupling.client.components

import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import kotlinx.browser.window
import kotlinx.coroutines.suspendCancellableCoroutine
import react.Props
import react.ReactNode
import react.useEffectOnce
import react.useState
import kotlin.coroutines.resume
import kotlin.math.round
import kotlin.math.roundToInt

data class Frame<out T>(val data: T, val delay: Int)

external interface FrameRunnerProps<S> : Props {
    var sequence: Sequence<Frame<S>>
    var speed: Double
    var child: (value: S) -> ReactNode
}

@ReactFunc
val FrameRunner by nfc<FrameRunnerProps<Any>> { props ->
    val (sequence, speed, children: (Any) -> ReactNode) = props
    val (frames) = useState { sequence.iterator() }
    var state by useState { frames.next().data }

    useEffectOnce {
        val start = window.performance.now()
        fun elapsed() = window.performance.now() - start
        fun Frame<*>.dueAt() = round(delay / speed)

        var next = frames.nextOrNull()
        while (next != null) {
            waitForFrame((next.dueAt() - elapsed()).roundToInt().coerceAtLeast(0))
            val now = elapsed()
            var current: Frame<Any> = next
            next = frames.nextOrNull()
            // Keep on-time ties in sequence order. Only skip frames whose deadline has passed.
            while (next != null && current.dueAt() < now && next.dueAt() <= now) {
                current = next
                next = frames.nextOrNull()
            }
            state = current.data
        }
    }
    +children(state)
}

private fun <T> Iterator<T>.nextOrNull(): T? = if (hasNext()) next() else null

private suspend fun waitForFrame(delay: Int) = suspendCancellableCoroutine { continuation ->
    val timer = window.setTimeout({ continuation.resume(Unit) }, delay)
    continuation.invokeOnCancellation { window.clearTimeout(timer) }
}
