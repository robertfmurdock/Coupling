package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.wrapper.playwright.Page
import com.zegreatrob.wrapper.playwright.findOne
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.promise
import kotlin.js.Promise
import kotlin.js.json
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

internal fun touchDragOnPairAssignments(
    test: suspend (suspend (PartyId, TouchDragSource) -> PairAssignmentsView) -> Unit,
) = CoroutineScope(Dispatchers.Default).promise {
    withAuthenticatedPage { page ->
        test { partyId, source ->
            page.native.asDynamic().setViewportSize(json("width" to 1280, "height" to 1200))
                .unsafeCast<Promise<Unit>>().await()
            page.goto("/${partyId.value}/pairAssignments/new")
            page.locator(".current-pair-assignments")
                .findOne("current pair assignments", timeoutMillis = 10_000)
                .waitForVisible(timeoutMillis = 10_000)
            val before = page.readView()
            val points = page.native.evaluate(prepareTouchDrag, source.selector).await()
            page.touchDrag(points)
            page.waitUntil(2_000) { page.native.evaluate(touchDragEnded).await() }
            // An unchanged view after the bounded wait is the observation, so the shared assertion reports it.
            page.waitUntil(2_000) { page.readView() != before }
            page.readView()
        }
    }
}

private external interface TouchDragPoints {
    val sourceX: Int
    val sourceY: Int
    val targetX: Int
    val targetY: Int
}

private val prepareTouchDrag: (String) -> TouchDragPoints = js(
    """(sourceSelector) => {
        window.MobileDragDrop.polyfill({forceApply: true});
        window.__touchEnded = false;
        document.addEventListener('dragend', () => { window.__touchEnded = true }, {once: true});
        const pairs = Array.from(document.querySelectorAll('[data-assigned-pair]'));
        const first = pairs[0].querySelector(sourceSelector).getBoundingClientRect();
        const second = pairs[1].querySelector('[data-player-id]').getBoundingClientRect();
        return {sourceX: Math.round(first.x + first.width / 2), sourceY: Math.round(first.y + first.height / 2),
            targetX: Math.round(second.x + second.width / 2), targetY: Math.round(second.y + second.height / 2)};
    }""",
)

private val touchDragEnded: () -> Boolean = js("() => window.__touchEnded === true")

/** Matches the WDIO touch pointer sequence: press, nudge, pause, move to the target, pause, release. */
private suspend fun Page.touchDrag(points: TouchDragPoints) {
    // Playwright's touchscreen only taps, so drive Chromium's touch input directly.
    val cdp = native.asDynamic().context().newCDPSession(native).unsafeCast<Promise<dynamic>>().await()
    suspend fun touch(type: String, x: Int, y: Int) {
        val touchPoints = if (type == "touchEnd") emptyArray() else arrayOf(json("x" to x, "y" to y))
        cdp.send("Input.dispatchTouchEvent", json("type" to type, "touchPoints" to touchPoints))
            .unsafeCast<Promise<Unit>>().await()
    }
    suspend fun moveTo(fromX: Int, fromY: Int, toX: Int, toY: Int, durationMillis: Int) {
        val steps = durationMillis / 20
        (1..steps).forEach { step ->
            touch("touchMove", fromX + (toX - fromX) * step / steps, fromY + (toY - fromY) * step / steps)
            delay(20.milliseconds)
        }
    }
    touch("touchStart", points.sourceX, points.sourceY)
    moveTo(points.sourceX, points.sourceY, points.sourceX + 40, points.sourceY, 200)
    delay(200.milliseconds)
    moveTo(points.sourceX + 40, points.sourceY, points.targetX, points.targetY, 300)
    delay(200.milliseconds)
    touch("touchEnd", points.targetX, points.targetY)
    cdp.detach().unsafeCast<Promise<Unit>>().await()
}

private suspend fun Page.waitUntil(timeoutMillis: Long, condition: suspend () -> Boolean) {
    val start = TimeSource.Monotonic.markNow()
    while (!condition() && start.elapsedNow().inWholeMilliseconds < timeoutMillis) delay(50.milliseconds)
}

private suspend fun Page.readView() = native.evaluate(readAssignedPairs).await().toView(
    openActions = listOf(SWAP_ACTION, MOVE_ACTION).filter { name ->
        native.asDynamic().getByRole("button", json("name" to name, "exact" to true)).count()
            .unsafeCast<Promise<Int>>().await() > 0
    },
)
