package com.zegreatrob.coupling.client.components

import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.act
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.render
import com.zegreatrob.wrapper.testinglibrary.react.external.Result
import kotlinx.browser.window
import react.ReactNode
import react.create
import kotlin.test.AfterTest
import kotlin.test.Test

class FrameRunnerTest {
    private val clock = FrameClock()
    private val paints = mutableListOf<Int>()
    private var reads = 0
    private lateinit var page: Result

    @AfterTest
    fun restore() {
        try {
            if (::page.isInitialized) page.rerender(ReactNode(""))
        } finally {
            clock.restore()
        }
    }

    private fun mount(offsets: Sequence<Int>, speed: Double = 1.0) {
        val frames = offsets.mapIndexed { index, offset ->
            reads++
            Frame(index, offset)
        }
        page = render {
            FrameRunner(frames, speed, child = {
                paints.add(it)
                ReactNode(it.toString())
            })
        }
    }

    private fun dance(paused: Boolean) = FrameRunner.create {
        sequence = sequenceOf(Frame("opening", 0), Frame("landing", 100))
        speed = 1.0
        child = { ReactNode(it.toString()) }
        this.paused = paused
    }

    @Test
    fun resumingKeepsTheRemainingTimeOnTheCurrentFrame() = asyncSetup {
        clock.install()
        page = render { +dance(false) }
        clock.fireNextAt(40)
    } exercise {
        page.rerender(dance(true))
        val pending = clock.pending
        act { clock.fireNextAt(500) }
        page.rerender(dance(false))
        val deadline = clock.nextDeadline
        act { clock.fireNextAt(560) }
        pending to deadline
    } verify { timing ->
        timing.assertIsEqualTo(0 to 560)
        page.container.textContent.assertIsEqualTo("landing")
    }

    @Test
    fun loadingStartsWithOnlyOneFrameAhead() = asyncSetup {
        clock.install()
    } exercise {
        mount((0..1400).asSequence().map { it * 100 })
    } verify {
        clock.pending.assertIsEqualTo(1)
        reads.assertIsEqualTo(2)
        page.container.textContent.assertIsEqualTo("0")
    }

    @Test
    fun leavingDuringLoadingCancelsTheNextFrame() = asyncSetup {
        clock.install()
        mount((0..1400).asSequence().map { it * 100 })
        act { clock.fireNextAt(100) }
    } exercise {
        page.rerender(ReactNode("Away"))
        val pending = clock.pending
        clock.fireNextAt(200)
        pending
    } verify { pending ->
        pending.assertIsEqualTo(0)
        clock.pending.assertIsEqualTo(0)
        reads.assertIsEqualTo(3)
        paints.assertIsEqualTo(listOf(0, 1))
    }

    @Test
    fun oneLateCallbackShowsTheCurrentFrameAndKeepsTheNextDeadline() = asyncSetup {
        clock.install()
        mount(sequenceOf(0, 100, 200, 300, 400, 500))
    } exercise {
        act { clock.fireNextAt(350) }
    } verify {
        paints.assertIsEqualTo(listOf(0, 3))
        reads.assertIsEqualTo(5)
        clock.pending.assertIsEqualTo(1)
        clock.nextDeadline.assertIsEqualTo(400)
    }

    @Test
    fun resumingPastTheEndAtDoubleSpeedShowsTheFinalFrameImmediately() = asyncSetup {
        clock.install()
        mount(sequenceOf(0, 100, 200, 300), speed = 2.0)
    } exercise {
        act { clock.fireNextAt(160) }
    } verify {
        page.container.textContent.assertIsEqualTo("3")
        clock.pending.assertIsEqualTo(0)
    }

    @Test
    fun lateCallbackKeepsOriginalDeadlinesAndTiesInOrder() = asyncSetup {
        clock.install()
        mount(sequenceOf(0, 100, 300, 300), speed = 2.0)
    } exercise {
        val firstDeadline = clock.nextDeadline
        act { clock.fireNextAt(80) }
        val secondDeadline = clock.nextDeadline
        act { clock.fireNextAt(150) }
        act { clock.fireNextAt(150) }
        firstDeadline to secondDeadline
    } verify { deadlines ->
        deadlines.assertIsEqualTo(50 to 150)
        paints.assertIsEqualTo(listOf(0, 1, 2, 3))
        page.container.textContent.assertIsEqualTo("3")
        clock.pending.assertIsEqualTo(0)
    }
}

private class FrameClock {
    private val browser = window.asDynamic()
    private val setTimeout = browser.setTimeout
    private val clearTimeout = browser.clearTimeout
    private val performanceNow = browser.performance.now
    private var now = 0
    private var id = 0
    private val timers = mutableMapOf<Int, Pair<Int, () -> Unit>>()
    val pending get() = timers.size
    val nextDeadline get() = timers.values.minOf { it.first }

    fun install() {
        browser.performance.now = { 1000 + now }
        browser.setTimeout = { callback: () -> Unit, delay: Int ->
            timers[++id] = now + delay to callback
            id
        }
        browser.clearTimeout = { handle: Int -> timers.remove(handle) }
    }

    fun fireNextAt(time: Int) {
        now = time
        val next = timers.minByOrNull { it.value.first } ?: return
        if (next.value.first <= now) timers.remove(next.key)?.second?.invoke()
    }

    fun restore() {
        browser.setTimeout = setTimeout
        browser.clearTimeout = clearTimeout
        browser.performance.now = performanceNow
    }
}
