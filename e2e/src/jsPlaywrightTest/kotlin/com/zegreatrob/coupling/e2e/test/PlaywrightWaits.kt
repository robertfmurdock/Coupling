package com.zegreatrob.coupling.e2e.test

import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** Polls [condition] until it holds or [timeoutMillis] passes, without failing, so the caller can report what it sees. */
internal suspend fun waitUntil(timeoutMillis: Long, condition: suspend () -> Boolean) {
    val start = TimeSource.Monotonic.markNow()
    while (!condition() && start.elapsedNow().inWholeMilliseconds < timeoutMillis) delay(50.milliseconds)
}
