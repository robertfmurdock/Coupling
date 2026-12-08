package com.zegreatrob.coupling.plugins.cleanup

import kotlin.test.Test
import kotlin.test.assertEquals

class WeeklyCleanupRotationTest {
    @Test
    fun `every focus area receives every strategy within one full cycle`() {
        val cycleLength = WEEKLY_CLEANUP_FOCUSES.size * WEEKLY_CLEANUP_STRATEGY_ROTATION.size

        val strategiesByFocus = (0 until cycleLength)
            .map(::weeklyCleanupRotation)
            .groupBy({ it.focus }, { it.strategy })
            .mapValues { (_, strategies) -> strategies.toSet() }

        val allStrategies = WEEKLY_CLEANUP_STRATEGY_ROTATION.toSet()
        assertEquals(WEEKLY_CLEANUP_FOCUSES.associateWith { allStrategies }, strategiesByFocus)
    }

    @Test
    fun `consecutive weeks visit every focus area before the strategy changes`() {
        val firstBlock = (0 until WEEKLY_CLEANUP_FOCUSES.size).map(::weeklyCleanupRotation)

        assertEquals(WEEKLY_CLEANUP_FOCUSES, firstBlock.map { it.focus })
        assertEquals(setOf(WEEKLY_CLEANUP_STRATEGY_ROTATION.first()), firstBlock.map { it.strategy }.toSet())
    }
}
