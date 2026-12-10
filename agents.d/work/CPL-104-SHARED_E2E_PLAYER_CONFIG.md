# CPL-104 — Move the player configuration E2E tests into shared tests

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 1 day. Covers 12 cases in
`PlayerConfigPageE2ETest` and its nested contexts. This is the first ordinary
page batch, so most of the time should go into adapter operations both
runners will reuse. CPL-103's first batch moved four cases in under two hours
by reusing the pilot's adapters, so it is a weak comparison.

**Started:** 2026-12-10 12:26 EST.

## Goal and constraints

Move every case in `PlayerConfigPageE2ETest` to `src/sharedE2eTest`, following
[shared E2E tests](../context/TESTING_BROWSER.md#shared-e2e-tests-and-the-playwright-pilot),
and delete the WDIO originals in the same commit. WDIO keeps running every
case in `check`. Playwright runs them opt-in.

This batch tests the shared-registration approach on an ordinary page, as the
[CPL-103 outcome](../work_completed/CPL-103-PLAYWRIGHT_MIGRATION_READINESS.md#outcome)
asked. Record three things:
1. How many adapter operations the batch added and how many it reused.
2. Whether every wait and absence check states its behavior.
3. Whether the shared tests read as clearly as the originals.

If the batch shows that shared registration hides timing or grows faster than
it is reused, update the guidance with the approach later batches should use.

## Feature Flow

A contributor runs `check`. Each player configuration scenario runs once
through the WDIO adapter, with the same setup and assertions as before.
`./gradlew :e2e:playwrightRun` runs the same test bodies through the
Playwright adapter.

## Plan and acceptance evidence

1. Inventory the discovered cases, their fixtures, assertions and the page
   operations they depend on.
2. Move the cases in one or more releasable commits. After each commit, the
   WDIO count in `check` stays the same (an originals-for-shared swap), and
   the Playwright count grows by the cases moved.
3. Where browser behavior could weaken a case, such as an absence check or a
   bounded wait, apply the same reversible fault on both runners.
4. Record the approach evaluation, and update the guidance if it changes.

## Execution Log
