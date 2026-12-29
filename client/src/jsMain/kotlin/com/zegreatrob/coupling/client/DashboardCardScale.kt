package com.zegreatrob.coupling.client

import kotlinx.coroutines.awaitCancellation
import react.useLayoutEffect
import web.events.addHandler
import web.html.HTMLElement
import web.window.resizeEvent
import web.window.window

internal fun useCardScale(panel: HTMLElement, widths: List<Int>) {
    useLayoutEffect(panel, widths) {
        if (widths.isEmpty()) return@useLayoutEffect
        fun resize() {
            val scale = cardScale(widths, panel.clientWidth, panel.clientHeight)
            panel.style.setProperty("--card-scale", scale.toString())
        }
        resize()
        val unsubscribe = window.resizeEvent.addHandler { resize() }
        try {
            awaitCancellation()
        } finally {
            unsubscribe()
            panel.style.removeProperty("--card-scale")
        }
    }
}

// Find the largest common scale that fits whole groups in order, without measuring each trial in the DOM.
private fun cardScale(widths: List<Int>, width: Int, height: Int): Double {
    var low = 0.0
    var high = minOf(1.4, width.toDouble() / widths.max())
    repeat(10) {
        val scale = (low + high) / 2
        val rows = rowsNeeded(widths, scale, width)
        // Include room for tilted portraits and labels, plus the 4px gap between rows.
        if (rows * 120 * scale + (rows - 1) * 4 <= height) low = scale else high = scale
    }
    return low
}

private fun rowsNeeded(widths: List<Int>, scale: Double, width: Int): Int {
    var rows = 1
    var used = 0.0
    for (group in widths) {
        if (used + group * scale > width) {
            rows++
            used = 0.0
        }
        used += group * scale + 4
    }
    return rows
}
