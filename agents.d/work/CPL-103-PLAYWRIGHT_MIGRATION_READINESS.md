# CPL-103 — Verify Playwright diagnostics and migration readiness

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-09; low confidence):** 3 days. Covers a
credential-safe trace, CI and failure-policy checks, and a small side-by-side
batch. The estimate assumes the current JSMints release provides enough
control over capture and reporting. An upstream change or a missing touch
binding could extend the work.

**Started:** 2026-12-10, about 7:00 a.m. EST.

## Goal

Decide whether Playwright is ready for incremental adoption in Coupling E2E.
[CPL-88](../work_completed/CPL-88-JSMINTS_PLAYWRIGHT_ASSESSMENT.md) proved that
both runners can discover shared Kotlin/Testmints cases and fail the same
assertion. Its Playwright trace also captured Auth0 tokens in the setup
arguments and network headers. Start from the opt-in pilot on `master` and
keep WDIO as the default until the maintainer approves an adoption slice.
The [JSMints runtime controls issue](https://github.com/robertfmurdock/jsmints/issues/1408)
tracks fixture-level tracing controls for the first slice.

## Feature Flow

- A contributor runs the Playwright pilot explicitly. A passing authenticated
  test produces its normal Gradle result. An authenticated failure identifies
  the test and gives the contributor a trace they can share.
- A CI pilot job provisions the browser and runs the same entry point. An
  assertion failure, an application browser warning or error, and a browser
  startup failure each surface in the appropriate Gradle and dashboard
  output. CI uploads only the verified diagnostic artifacts.
- Maintainers compare a small mapped batch on both runners and use the
  evidence to decide whether to switch that batch in a separate slice.

## Slices and acceptance evidence

1. **Make authenticated traces safe to share.** Use the existing authenticated
   retired-player case to compare the candidate artifact with the sanitized
   WDIO bundle. Exercise a deliberate failure with synthetic credential
   sentinels in evaluated arguments, request headers, cookies, URLs, and
   bodies where applicable. Verify that the shareable archive excludes them
   while retaining enough page state, console output, and network information
   to diagnose the failure. Test the artifact path for a capture or
   sanitization failure so CI cannot upload the raw archive. If the published
   JSMints API cannot meet this contract, record the smallest upstream change
   needed and leave authenticated trace retention disabled.
2. **Prove failure and reporting parity.** Run the pilot through CI with
   explicit browser provisioning. Observe a deliberate assertion failure, a
   browser warning or error that would fail WDIO, and a browser launch failure
   before a page exists. Verify the primary failure remains actionable when
   capture fails. Confirm which artifacts and test results reach Gradle, the
   dashboard, and CI uploads. Check that ordinary `check` still schedules
   WDIO without launching or provisioning a Playwright browser.
3. **Run a small mapped migration batch.** Use the shared retired-player case
   as a control and assess the two active touch drag/drop cases. Record the
   discovered case names, fixtures, assertions, and required browser input.
   Verify equivalent touch input and resulting player or pin changes on both
   runners. Introduce the same reversible behavior fault where browser
   semantics could weaken the evidence. Keep WDIO coverage for any case that
   lacks a passing equivalent.

## Decision

Recommend a first independently releasable adoption slice if the evidence
meets all three gates. Otherwise, record the unmet gate and the condition for
revisiting it. Full case mapping and coverage transfer belong to adoption.
Visual evidence capture and welcome performance measurement remain separate
WebDriver consumers with their own replacement decisions.

## Execution Log

- JSMints 6.17.0 lets a fixture delay tracing and control it through
  `page.context`. Passing `startTracingAutomatically = false` lets the
  fixture start a recording after Auth0 cache seeding, and failure retention
  still covers it. A failed export is attached to the original failure and
  the context still closes. Authenticated requests made during the recording
  can still carry credentials, so slice 1 still needs a sanitized artifact.
  [Upstream change](https://github.com/robertfmurdock/jsmints/commit/a4ec823ff) ·
  [Runtime controls issue](https://github.com/robertfmurdock/jsmints/issues/1408)
