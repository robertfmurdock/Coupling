package com.zegreatrob.coupling.plugins.cleanup

import kotlin.test.Test
import kotlin.test.assertEquals

class WeeklyCleanupAgentGateTest {
    @Test
    fun `candidate-list strategies need the agent only when the list has candidates`() {
        val listStrategies = listOf("dead-code", "build-warnings", "test-grooming")

        assertEquals(
            listStrategies.associateWith { listOf(false, true) },
            listStrategies.associateWith { strategy -> listOf(0, 1).map { weeklyCleanupAgentRequired(strategy, it) } },
        )
    }

    @Test
    fun `judgment strategies always need the agent`() {
        val judgmentStrategies = listOf("boundary-check", "suggest-new-strategy")

        assertEquals(
            judgmentStrategies.associateWith { true },
            judgmentStrategies.associateWith { weeklyCleanupAgentRequired(it, candidateCount = 0) },
        )
    }

    @Test
    fun `every rotated strategy has a gate decision`() {
        assertEquals(
            WEEKLY_CLEANUP_STRATEGY_ROTATION.toSet(),
            (WEEKLY_CLEANUP_CANDIDATE_LIST_STRATEGIES + WEEKLY_CLEANUP_JUDGMENT_STRATEGIES).toSet(),
        )
    }
}
