# CPL-109 — Give each Gradle invocation its own test run identifier

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; medium confidence):** 4 hours. Assumes the
identifier can come from a per-build service or an execution-time value
without restructuring the test logging plugin. The main uncertainty is
whether the JS test environment and the JVM listener can read the same
per-build value.

**Started:** 2026-12-10 approximately 20:52 EST.

**Completed:** 2026-12-10 approximately 21:06 EST, when the implementation
commit was integrated on `master` and history validation completed. Elapsed
and focused time were each approximately 15 minutes; the existing cached build
and local stack reduced setup time below the initial estimate.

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

## Outcome

Each invocation obtains a fresh ID shared by its executed tests and current-run
validator. Test tasks remain eligible for up-to-date and cache reuse.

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
- `validateTestJsonlHistory` accepted the accumulated distinct runs.

## Closeout review

- **Trigger → build tasks:** `check` runs the existing test tasks. The new
  [build service](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/testlogging/TestRunIdentifier.kt)
  owns the invocation ID; the existing
  [test logging convention](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/testLogging.gradle.kts)
  passes it to listeners and JS markers, while the
  [E2E task](../../e2e/build.gradle.kts) supplies it to the runner.
- **Verification:** the existing [root build](../../build.gradle.kts) supplies
  the same service value to current-run validation. The
  [TestKit scenario](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/testlogging/TestRunIdentifierTest.kt)
  exercises two test tasks across cached invocations and checks up-to-date reuse;
  full-build and history evidence covers the JS and E2E handoffs.
- **Whole-change review:** reviewed the test scenario, Gradle task and service
  design, architecture and code style. No further refactor or convention change
  was needed. The standalone validator does not order itself after independently
  requested test tasks; `check` supplies the finalizer ordering used above.
