# CPL-105 — Move the party and pin configuration E2E tests into shared tests

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 1 day. Covers 12 cases:
`PartyListPageE2ETest` (3), `PartyConfigPageE2ETest` (5) and
`PinConfigE2ETest` (4). It assumes most page operations are forms and lists
that need few new adapter operations. Creating a new party navigates
mid-flow, which may need care with waits.

**Started:** 2026-12-10, approximately 15:10 EST, from the session record.
**Completed:** 2026-12-10, approximately 16:45 EST, after validation on master.
**Elapsed:** about 1 hour 35 minutes, including an interruption and waiting
for the Auth0 limit. **Focused:** approximately 1 hour, with uncertainty from
the interrupted session. The estimate overestimated the work itself, although
the repeated authentication and validation took substantially longer than the
page migration.

**Reopened:** 2026-12-10, approximately 17:18 EST, for the owner's readability
review. The gap followed the initial closeout. **Completed again:** approximately
17:22 EST after the follow-up checks, with roughly 5 minutes of additional
focused work and validation; the earlier review time is approximate.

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
Each runner allocates one credential shared by its browser and SDK fixtures.

## Outcome

The twelve cases have one shared body each and run through both adapters.
WDIO's existing 67 cases remain; three fixture tests bring its total to 70.
Playwright includes the twelve moved cases. The fixture and fault evidence are
described below. The E2E browser and SDK share one token
for the runner's lifetime, restoring the suite-wide behavior and reducing the
original two allocations to one.

## Closeout Review

**Component map.** The shared
[`PartyAndPinConfigE2ETest`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PartyAndPinConfigE2ETest.kt)
holds scenarios and page-opening waits. Shared
[`PartyAndPinViews`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PartyAndPinViews.kt)
reads DOM snapshots into named views. The tests use generic
[`E2eBrowser`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/E2eBrowser.kt)
operations implemented by the WDIO and Playwright adapters, with SDK-created
disposable parties. The new
[`E2eRunCredentials`](../../e2e/src/browserTestSupport/kotlin/com/zegreatrob/coupling/e2e/test/E2eRunCredentials.kt)
shares a lazy token response between `TestLogin` and the SDK. The sandbox
smoke retains its separate audience and token path.

**Evidence walkthrough.** `partyListShowsOwnedParties` observes only its two
owned parties; the navigation cases follow their links. `partyEditsAreSavedAndReloaded`
checks the saved values after reopening the form, and `deletingPartyRemovesItsCard`
checks its owned card is absent. Pin cases create and open a pin, read its
attributes, and confirm deletion after the pin list loads. Reversible faults
on both runners caught skipped navigation, deletion and save. The
[`E2eRunCredentialsTest`](../../e2e/src/jsE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/E2eRunCredentialsTest.kt)
checks repeated, overlapping and failed allocations against a fake provider.

**Whole-change review.** Reviewed the slice against Testmints and the shared
E2E guidance, including the owner's instruction that page navigation own its
readiness wait. Removed the pin page objects after confirming their last use
was migrated. The pin deletion fault exposed and fixed a false positive while
the list loaded. The token change repairs the per-scenario login introduced
by the earlier shared-test lifecycle. No production application behavior or
visuals changed. The full check and opt-in Playwright suite passed after Auth0
accepted the single request again.
The follow-up readability review moved the snapshot scripts and conversion to
named views, replaced double template invocation with named fixtures, and moved
the party restoration into teardown. Both runners continue to use the same
snapshot scripts and page-opening waits.

## Execution Log

- Migrated the three party-list, five party-configuration and four
  pin-configuration scenarios into one shared suite. Each scenario owns its
  fixture party; the list scenario owns two. Both adapters gained generic link
  and checkbox lookups. The WDIO `randomInt` helper remains for other suites.
  Removed `PinConfigPage` and `PinListPage` after searching all `e2e/src`
  references confirmed the migrated pin tests were their last consumers.
- A reversible skipped pin deletion exposed an empty-list false positive while
  the destination was loading. The test now waits for the loaded pin list.
  On both runners, skipping each of party deletion, pin deletion, party-card
  navigation, new-party navigation, pin-card navigation and the party save
  produced the corresponding failure. Restored the actions after these checks.
- A full `check` passed during migration. A later Playwright run passed the
  twelve migrated cases but another existing player test failed on a WebSocket
  handshake 403 reported by the browser log policy.
- Shared page-opening steps own the navigation and readiness wait, with the
  same readiness steps used after actions that navigate from another page.
- The final full-suite attempts reached the shared cases but failed in later
  tests when the Auth0 token response lacked `access_token`. WDIO masked the
  resulting `TestLogin.auth0Storage` null exception with an `includes` error;
  a temporary local diagnostic exposed the original stack and was removed.
  The focused touch test passed separately. A final passing full check remains
  the commit gate.
- Follow-up diagnostic: Auth0 reported `invalid_grant` and too many logins for
  the same username or email during the full E2E run. Shared WDIO scenarios
  currently request a token for every test, and this batch adds twelve such
  sign-ins. Temporary error logging was removed. The owner directed that the
  entire run share one token. The SDK and browser now use one lazily allocated
  credential per runner process, including overlapping requests. The sandbox
  smoke uses a different audience and retains its own token request.
- A full check after the change received `too_many_attempts` from Auth0 on its
  one initial token request. The fake-provider fixture scenarios show that a
  rejected allocation is shared as well, so the run does not retry it. The
  live full-suite gate remains outstanding until the provider accepts a login.
- History review: before CPL-103, WDIO's shared bootstrap obtained one SDK
  token and one browser token for the suite. CPL-103 added a browser login per
  shared scenario; this batch increased those requests. The replacement uses
  one token for both consumers throughout each E2E runner process. The fixture
  test first failed with three requests; the shared deferred made repeated and
  overlapping calls return the same allocation.
- Auth0's `limit_sul` event identified a per-user login rate limit; an earlier
  `limit_mu` event identified IP throttling. After the limit cleared, the full
  check and opt-in Playwright run completed with the single-token fixture.
- Reopened for the owner's readability request. Snapshots now have formatted
  scripts and named party and pin views; the two-party fixture no longer has a
  default alias for the second party. Fixture restoration runs in teardown, and
  named templates replace double invocation.
