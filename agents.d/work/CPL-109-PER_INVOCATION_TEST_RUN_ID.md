# CPL-109 — Give each Gradle invocation its own test run identifier

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; medium confidence):** 4 hours. Assumes the
identifier can come from a per-build service or an execution-time value
without restructuring the test logging plugin. The main uncertainty is
whether the JS test environment and the JVM listener can read the same
per-build value.

**Started:** 2026-12-10 approximately 20:52 EST.

## Goal and constraints

Every Gradle invocation that runs tests should write its structured test log
under a fresh `run_id`, whether or not the configuration cache is reused. The
`run_id` should stay shared across tasks within one invocation.

Today the precompiled `testLogging` plugin generates the UUID at
configuration time (`getTestRunIdentifier()`). Each test task's `doFirst` captures
it, and `e2eRun` copies it into its environment at configuration time. A run
that reuses the configuration cache therefore reuses the previous run's
identifier. `validateTestJsonl` then merges both runs' lines. In CPL-103, the
merge reported 28 violations from an earlier run as failures of a run that had
none. The workaround was to run without the configuration cache.
[Test logging plugin](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/testLogging.gradle.kts) ·
[CPL-103 log](../work_completed/CPL-103-PLAYWRIGHT_MIGRATION_READINESS.md#execution-log)

Keep the configuration cache usable, and avoid making test tasks out of date
only because the identifier changed.

## Feature Flow

A contributor runs `check` twice with a reused configuration cache. Each
invocation's JVM, Kotlin/JS and E2E tests write `test.jsonl` lines under one
new `run_id`. `validateTestJsonl` validates only that run, and history
validation sees two distinct runs.

## Plan and acceptance evidence

1. Reproduce the problem: two `check` runs that reuse the configuration cache
   write the same `run_id`. Use a Gradle TestKit test in `coupling-plugins`
   if it can show the reuse.
2. Supply the identifier at execution time to the JVM listener, the Kotlin/JS
   start and finish markers, and the `COUPLING_TEST_RUN_ID` environment.
   Verify that two cached invocations produce distinct `run_id` values, and
   that test tasks stay up to date when nothing else changed.

## Execution Log

- A TestKit fixture reproduced the cached UUID reuse with two JVM test tasks.
  A shared Gradle build service now supplies the identifier at execution time;
  test listeners, JS markers, E2E environment and current-run validation use
  the same service without making the identifier a test input.
- A full `check` recorded the same ID for JVM, JS and E2E events. A subsequent
  cached `check` left those tasks up to date and selected a fresh ID for
  validation. Two forced JVM/JS executions also shared an ID within each
  invocation and produced distinct IDs across cached invocations. The focused
  TestKit fixture covers reuse and up-to-date behavior.
