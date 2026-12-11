# CPL-91 — Review authenticated fixture ownership and route readiness

**Work card protocol: 3**

## Goal and constraints

Apply the [closeout review](../context/WORK_CLOSEOUT.md#closeout-review) to
[CPL-86 — Reuse authenticated fixture ownership](../work_completed/CPL-86-AUTHENTICATED_FIXTURE_REUSE.md).
Produce a worked example on this card that explains how a capture owns its
fixture through cleanup and how a route reports that its action is usable.
Keep CPL-86 as the snapshot of its original delivery. Fix concrete findings
within its existing contracts and give distinct outcomes their own follow-up.

## Feature Flow

- **Browser capture → Browser test support → SDK.** An authenticated
  overview or participation capture supplies a party template and a callback
  that seeds and captures the fixture. `withDisposableParty` assigns a unique
  ID, saves the party through the SDK, passes the owned party to the callback,
  and deletes that ID when the callback exits. Review the later sandbox smoke
  caller as evidence of reuse and date its introduction separately from CPL-86.
- **Client route → Client logging → Local export.** The party list and
  current pairs routes call `RouteLifecycle.ready()` when their actions are
  usable. Lifecycle records carry the status and usability through browser
  logging to local export. Trace the distinct outcomes for missing data,
  failure, and cancellation where the callers or tests exercise them.

## Acceptance evidence

- The component map uses the two CPL-86 delivery commits to identify what
  was introduced, changed in place, or reused. It links current callers and
  owners and shows which component controls the party ID, cleanup, and the
  point at which the route action becomes usable.
- The test walkthrough starts with the archived overview and participation
  capture evidence, then follows the fixture handoff inward. Link exact
  scenarios and explain what their assertions establish about overlapping
  runs, preservation of an existing party, and cleanup after failure or
  cancellation. In the route branch, distinguish what the log-history test
  proves about exported records from evidence that callers signal readiness
  at the right time.
- The review records consequential gaps and their disposition. Assess
  whether existing assertions cover save and delete failures, including
  what the caller sees when the capture and cleanup both fail. Use the
  normal slice and validation procedure for warranted fixes and refresh the
  example against the resulting code.

## Outcome

The review traced the original capture callers, the later sandbox smoke caller,
and both route readiness callbacks. The fixture and Party List tests now check
ownership and readiness at the point each contract matters.

## Closeout review

### Component map

```mermaid
flowchart LR
    capture["Browser capture"] -->|template and callback| fixture("withDisposableParty")
    fixture -->|save details and delete owned ID| sdk["SDK"]
    fixture -->|owned ID| capture
```

Rounded denotes the new helper. Square denotes an existing stage.

- **Browser capture.** CPL-86 changed [CaptureFixture](../../e2e/src/jsVisualEvidence/kotlin/com/zegreatrob/coupling/e2e/visual/CaptureFixture.kt) to route
  overview and participation through its new `capturePartyEvidence` adapter.
  The adapter wraps the existing [capture runner](../../e2e/src/jsMain/kotlin/com/zegreatrob/coupling/e2e/visual/CaptureEvidence.kt)
  so preparation and screenshots share the fixture lifetime. Preparations
  seed and navigate with the assigned ID. Other named fixtures still call
  the runner directly.
- **Browser test support → SDK.** CPL-86 introduced
  [withDisposableParty](../../e2e/src/browserTestSupport/kotlin/com/zegreatrob/coupling/e2e/test/DisposableParty.kt). It allocates an ID, saves
  before invoking the callback, and deletes that ID under `NonCancellable`.
  The existing [save](../../sdk/src/commonMain/kotlin/com/zegreatrob/coupling/sdk/SdkSavePartyCommandDispatcher.kt) and
  [delete](../../sdk/src/commonMain/kotlin/com/zegreatrob/coupling/sdk/SdkDeletePartyCommandDispatcher.kt) dispatchers send party
  details and the party ID to the existing GraphQL mutations. The later
  [CPL-74 sandbox smoke](../../e2e/src/jsSandboxSmoke/kotlin/com/zegreatrob/coupling/e2e/test/SandboxWebSocketSmoke.kt) caller queries the
  callback's returned ID after cleanup.
- **Client route → Client logging → Local export.** CPL-86 changed
  [PartyListPage](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/party/PartyListPage.kt) and [CurrentPairsPage](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/pairassignments/CurrentPairsPage.kt) to pass
  [RouteLifecycle.ready](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/routing/RouteLifecycle.kt) as a parameterless callback.
  The existing [New Party link](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/party/PartyList.kt) and [saved-pairs view](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/pairassignments/PairAssignments.kt) invoke it from effects
  after their render commits. Current Pairs forwards the callback through its
  [socket wrapper](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/pairassignments/SocketedPairAssignments.kt).
  The lifecycle emits terminal outcomes and timing to browser logging.
  [ClientLogCapture](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/ClientLogCapture.kt) retains the structured fields and supplies the
  local JSONL export.

### Test walkthrough

A contributor can capture an authenticated contribution view while another
capture uses the same template, and can inspect when a route became usable.

- **Browser capture.** [`captureNamedFixture`] checks for a completed capture
  after preparation waits for the expected route content.
  [CPL-86 records a successful capture for each view](../work_completed/CPL-86-AUTHENTICATED_FIXTURE_REUSE.md#execution-log).
- **Browser test support.** [`overlappingUsesOfOneFixtureOwnSeparateParties`]
  checks all three IDs during overlap, then checks that only the inner fixture
  disappears at its cleanup and that the original party survives both uses.
  [`failingUseCleansUpItsPartyAndPreservesTheFailure`] checks the returned
  failure and final store. [`cancelledUseLetsTheDeleteCommandFinish`]
  verifies the party is present before cancellation and gone after a
  suspending delete.
- **SDK.** The later [`verifySandbox`] check reads back the saved fixture
  during use and verifies the same ID no longer resolves after cleanup.
- **Client route.** The [earlier authenticated calibration](../work_completed/CPL-62-AUTHENTICATED_PERFORMANCE_CALIBRATION.md#outcome)
  recorded route events with matching query traces in the JSONL export.
  At the component boundary, [`partyListReadinessIsRecordedAfterItsDestinationActionRenders`]
  checks that the new-party destination is present at the single readiness callback. [`readinessObservesTheSavedPairsAndPrepareLinkTogether`]
  inspects the saved pair and prepare link inside the callback.
- **Client logging → Local export.** [`routeLifecycleEventsAreTypedCorrelatedAndOncePerNavigation`]
  checks typed success records, distinct navigation IDs, and trace
  correlation in retained history.
  [`routeQueryFailureAndCancellationAreLoggedWithoutChangingThrownErrors`]
  checks missing-data, failure, and cancellation outcomes and thrown error
  identity. The calibration exercises the export.

### Remaining evidence gaps

The fixture tests use accepting save and delete dispatchers. They cover
cleanup after a failed or cancelled callback. They do not exercise rejection
of provisioning or deletion, or suppression of a delete failure when the
callback has already failed. The SDK save dispatcher reports acceptance after
executing the mutation without inspecting its response. A stronger
acknowledgement contract would require SDK-level work and evidence. The
sandbox readback covers the successful save and delete path.

## Execution Log

- Selected CPL-86 because overlapping captures make fixture ownership
  observable and the route branch illustrates the difference between a
  record-format assertion and verification of when a caller emits it.
- The overlap assertion now catches an inner cleanup that deletes the outer
  fixture while leaving the same party count. The Party List assertion now
  catches readiness fired from render before the destination link exists.
  Temporary faults demonstrated both failures, and the original callback
  and dispatcher behavior were restored.

[`captureNamedFixture`]: ../../e2e/src/jsVisualEvidence/kotlin/com/zegreatrob/coupling/e2e/visual/CaptureFixture.kt#L31
[`overlappingUsesOfOneFixtureOwnSeparateParties`]: ../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/DisposablePartyTest.kt#L21
[`failingUseCleansUpItsPartyAndPreservesTheFailure`]: ../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/DisposablePartyTest.kt#L37
[`cancelledUseLetsTheDeleteCommandFinish`]: ../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/DisposablePartyTest.kt#L49
[`verifySandbox`]: ../../e2e/src/jsSandboxSmoke/kotlin/com/zegreatrob/coupling/e2e/test/SandboxWebSocketSmoke.kt#L45
[`partyListReadinessIsRecordedAfterItsDestinationActionRenders`]: ../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/ClientNavigationTest.kt#L56
[`readinessObservesTheSavedPairsAndPrepareLinkTogether`]: ../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/pairassignments/PairAssignmentsTest.kt#L34
[`routeLifecycleEventsAreTypedCorrelatedAndOncePerNavigation`]: ../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/ClientLogHistoryTest.kt#L338
[`routeQueryFailureAndCancellationAreLoggedWithoutChangingThrownErrors`]: ../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/ClientLogHistoryTest.kt#L366
