package com.zegreatrob.coupling.plugins.cleanup

internal val WEEKLY_CLEANUP_CANDIDATE_LIST_STRATEGIES = setOf("dead-code", "build-warnings", "test-grooming")

internal val WEEKLY_CLEANUP_JUDGMENT_STRATEGIES = setOf("boundary-check", "suggest-new-strategy")

internal fun weeklyCleanupAgentRequired(strategy: String, candidateCount: Int): Boolean =
    strategy in WEEKLY_CLEANUP_JUDGMENT_STRATEGIES || candidateCount > 0
