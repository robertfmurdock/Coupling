# CPL-105 — Move the party and pin configuration E2E tests into shared tests

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 1 day. Covers 12 cases:
`PartyListPageE2ETest` (3), `PartyConfigPageE2ETest` (5) and
`PinConfigE2ETest` (4). It assumes most page operations are forms and lists
that need few new adapter operations. Creating a new party navigates
mid-flow, which may need care with waits.

## Goal and constraints

Move these cases to `src/sharedE2eTest`, following
[shared E2E tests](../context/TESTING_BROWSER.md#shared-e2e-tests-and-the-playwright-pilot),
and delete the WDIO originals in the same commit. WDIO keeps running every
case in `check`. Playwright runs them opt-in. The party list cases must not
depend on parties other tests create. Use owned disposable parties and assert
only on those.

## Feature Flow

A contributor runs `check`. The party list, party configuration and pin
configuration scenarios run once through the WDIO adapter.
`./gradlew :e2e:playwrightRun` runs the same test bodies through Playwright.

## Plan and acceptance evidence

1. Inventory the discovered cases, their fixtures, assertions and page
   operations.
2. Move them in releasable commits. The WDIO count in `check` stays the same,
   and the Playwright count grows by the cases moved.
3. Apply the same reversible fault on both runners wherever an absence check,
   navigation wait or saved-then-reloaded value could pass for the wrong
   reason.

## Execution Log
