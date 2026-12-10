# CPL-112 — Keep a sanitized trace when a shared E2E test fails

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 2 hours. One slice in the
Playwright trace harness, plus a check of WDIO's failure diagnostics for
shared tests. The main uncertainty is whether a Mocha `afterEach` hook
registered at runtime reliably sees each test's final state. CPL-111's first
slice took about an hour, so it is a weak comparison.

**Started:** 2026-12-10 14:47 EST.

## Goal and constraints

Shared E2E tests on Playwright keep no trace when they fail. CPL-111 found
this, and it was already the case on `master`:
- `withShareableTrace` keeps an archive only when its block throws.
- Testmints catches a shared template's exercise and verify failures inside
  the template wrapper, lets the wrapper return, and throws after it, so
  template teardown always runs (`Setup.runTest`).
- The trace therefore stops cleanly and is thrown away.

Traces stopped covering these cases when CPL-103 moved them into shared
templates.

Decide retention from the test's real outcome. A failing test must leave a
sanitized archive at the configured path, and a passing test must leave none.
Keep the existing sanitization: credential headers, cookies and known tokens
are removed, and the raw recording is always deleted. Check that WDIO's
failure diagnostics cover a failing shared test too.

## Feature Flow

A shared test runs through `withAuthenticatedPage`, which starts this
test's recording on the run's page. Mocha's `afterEach` hook reads the
test's state. If the test failed, the hook stops the recording into staging,
sanitizes it and writes the archive. Otherwise it discards the recording.

## Plan and acceptance evidence

1. Split recording from retention, and decide retention in a root
   `afterEach` hook.
   - A deliberate failing assertion in a shared test leaves one sanitized
     archive, with no JWTs and redacted authorization headers.
   - A passing run leaves no archive.
   - `ShareableTraceTest` still passes.
2. Make the same deliberate failure on WDIO and record whether its
   diagnostics bundle covers the shared test.

## Execution Log
