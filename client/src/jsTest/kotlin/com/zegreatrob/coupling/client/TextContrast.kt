package com.zegreatrob.coupling.client

import kotlinx.browser.window
import org.w3c.dom.Element
import org.w3c.dom.HTMLElement
import kotlin.math.pow

internal fun HTMLElement.textContrast(): Double {
    val style = window.getComputedStyle(this)
    return contrastRatio(style.color, style.backgroundColor)
}

internal fun HTMLElement.textContrastAgainstNearestBackground(): Double = contrastRatio(window.getComputedStyle(this).color, nearestBackgroundColor())

private fun Element.nearestBackgroundColor(): String = generateSequence(this) { it.parentElement }
    .map { window.getComputedStyle(it).backgroundColor }
    .firstOrNull { !it.startsWith("rgba") || !it.endsWith(", 0)") }
    ?: "rgb(255, 255, 255)"

private fun contrastRatio(foreground: String, background: String): Double {
    val foregroundLuminance = foreground.relativeLuminance()
    val backgroundLuminance = background.relativeLuminance()
    return (maxOf(foregroundLuminance, backgroundLuminance) + 0.05) /
        (minOf(foregroundLuminance, backgroundLuminance) + 0.05)
}

private fun String.relativeLuminance(): Double {
    val channels = substringAfter("(").substringBefore(")").split(",").take(3)
        .map { it.trim().toDouble() / 255 }
    val linear = channels.map { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
    return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2]
}
