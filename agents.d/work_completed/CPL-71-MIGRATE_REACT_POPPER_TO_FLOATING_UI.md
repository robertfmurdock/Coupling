# CPL-71 — Migrate React Popper to Floating UI

**Work card protocol: 2**

## Goal

Use `org.jetbrains.kotlin-wrappers:kotlin-floating-ui-react-dom` from the existing Wrappers BOM for the assignment action popover, contribution menu, and demo callouts. Remove the separately versioned React Popper binding and the `PopperInstance.styleFor` adapter that bridges its obsolete CSS type. Keep each surface’s existing triggers, dismissal and focus behavior, preferred placement, positioning strategy, and appearance.

## Positioning flow

```text
Existing trigger and visibility state
    → reference element + preferred placement
    → useFloating with the middleware that preserves current behavior
         (PairAssignmentBoard directly; contribution menu and demo via useCouplingPopUpPosition)
    → floatingStyles on the popup + resolved placement and arrow coordinates
    → positioned popup, updated while its elements are mounted
```

The assignment board owns its fixed-position action popover and calls `useFloating` itself. The contribution menu and demo own their anchors and preferred placements and pass them to `useCouplingPopUpPosition` in `CouplingPopUp.kt`. That hook owns the shared absolute strategy, middleware, arrow ref and `autoUpdate` lifecycle. `CouplingPopUp` renders the shared popup and arrow from the hook's computed styles and resolved placement. Keep the existing arrow markup and styling. Replace the read of `data-popper-placement` and Popper's arrow styles with the resolved placement and `middlewareData.arrow`, including valid zero coordinates.

React Popper supplies behavior through default modifiers. Check the existing edge behavior and configure the equivalent `flip` and `shift` middleware where needed. Use `offset(10)` for the two callouts that currently request that gap. Wire `autoUpdate` to the elements’ lifecycle so open popups track scrolling and resizing without leaving observers active after dismissal. Use the wrappers’ typed `floatingStyles` directly on the positioned element.

[Kotlin wrapper](https://github.com/JetBrains/kotlin-wrappers/tree/2026.11.5/kotlin-floating-ui-react-dom) · [Popper migration guide](https://floating-ui.com/docs/migration) · [Arrow middleware](https://floating-ui.com/docs/arrow)

## Outcome

The assignment action popover, the contribution menu and the demo callouts are positioned with Floating UI and keep their triggers, dismissal, focus behavior, preferred placements and edge handling. The demo callouts now appear beside their highlighted elements instead of at the page origin. React Popper and its style adapter are removed. No scope remains. Remove the local `components/external/floatingui` bindings for `flip`, the no-option `shift` and the ref-based `arrow` once the Kotlin wrapper covers them.

**Visual evidence:** [#3498](https://github.com/robertfmurdock/Coupling/issues/3498)

## Acceptance evidence

- Run the existing assignment and contribution interaction tests. Use focused browser coverage for geometry, since a DOM-only test cannot establish rendered placement. Check an open popup after scrolling or resizing and one near an edge where it must reposition. A missing update should leave the popup at stale coordinates, and missing overflow handling should push it outside the viewport.
- Exercise the contribution menu at its preferred placement and at an edge, and the demo callouts across their placement changes. Check that the arrow stays on the edge facing the trigger, including when the resolved placement differs from the requested one. A regression would leave the arrow on the old edge or detached from the trigger.
- Verify the client’s resolved dependencies and production build no longer require `kotlin-react-popper` or React Popper. Run `./gradlew check` for each slice under the [work-card delivery protocol](../context/WORK_CHECKLIST.md).

## Execution Log

- **Slice 1 — assignment action popover.** `PairAssignmentBoard` positions the portaled action with `useFloating` (`bottom-start`, `fixed`, `flip`, `shift`, `autoUpdate` while mounted) and applies `floatingStyles` directly. New `PageLayoutTest` browser scenarios cover the action following its card when the board scrolls and flipping above and shifting left from a card at the viewport's bottom-right corner. They passed on React Popper before the migration. Removing `autoUpdate`, `flip`, or `shift` in turn made the matching scenario fail with stale or overflowing coordinates. The existing keyboard and click swap tests in `CurrentPairAssignmentsPanelTest` still cover invoking the action.
- **Wrapper gap.** At BOM 2026.11.5, `kotlin-floating-ui-react-dom` has no `flip` binding, and its `ShiftOptions` declares `mainAxis`, `crossAxis` and `limiter` as required. `components/external/floatingui` declares no-argument `flip()` and `shift()` from `@floating-ui/react-dom` to reproduce React Popper's default `flip` and `preventOverflow`. Remove them when the wrapper covers these defaults.
- **Delivery.** Floating UI is bundled rather than added to `cdn.settings.json`. It lands in the route-scoped `PairAssignmentsKt` chunk and imports the CDN React. Bundling avoids a second `@floating-ui/dom` copy, because the wrapper imports `autoUpdate` from that package directly. `kotlinUpgradeYarnLock` added the `@floating-ui/*` packages.
- **E2E flake during the slice 1 gate.** The first `check` failed `PrepareToSpinPageE2ETest.touchDropMovesAnAssignedPinWithoutOpeningItsAction` while waiting for `.current-pair-assignments`. Its diagnostic snapshot was on another test's party (`…-PairAssignmentsPageE2ETest/pairAssignments/new`) and recorded no browser warnings or errors. `cardActionsSwapPlayersAndMovePinsAndPersistAfterReload`, which uses the migrated action, passed. A rerun on the same source passed.
- **Slice 2 — contribution menu and demo callouts.** `useCouplingPopUpPosition` in `CouplingPopUp.kt` owns the shared positioning: `absolute`, `offset(10)`, `flip`, `shift`, `arrow` on a React ref, and `autoUpdate` while mounted. The contribution menu and the demo pass only their anchor and preferred placement. `CouplingPopUp` applies `floatingStyles` and the floating ref, and puts the arrow on the resolved side using `middlewareData.arrow`, zero coordinates included. The menu's trigger callback now takes the trigger `HTMLElement`. New `CouplingPopUpLayoutTest` browser scenarios cover the menu at its preferred `right` placement, the menu flipping left from a right-edge trigger, and demo frames moving from the party-name callout to the player callout. Faults that put the arrow on the requested side, dropped the arrow coordinates, or removed `flip` each failed the matching scenario.
- **Demo callout was mispositioned on React Popper.** The demo scenario failed before the migration: the party-name callout rendered at `(0, 0)` with its arrow away from the field. `DemoPageFrame` passed `popperRef.current` during render, but the popup mounted only after the reference arrived, so Popper never received the popup element. Its `forceUpdate` calls ran against that stale instance. Floating UI's reactive `elements` and floating ref fix it. In the 741×413 test viewport the `bottom-start` callout correctly flips above the field, so the demo scenario asserts that the arrow faces each highlighted element rather than naming a fixed side.
- **Popper removed.** This slice removed the last uses: the contribution menu, the demo frame and `DemoAnimationState`. It also removed `kotlin-react-popper` from `client`, `client:components`, the dependency BOM and the version catalog, the `react-popper` CDN import, and `PopperInstance.styleFor`. `client` now declares `kotlin-floating-ui-react-dom` for `Placement`. `kotlinUpgradeYarnLock` dropped `react-popper` and `@popperjs/core`. Verified that neither module's `jsRuntimeClasspath` resolves Popper, that `cdn.json` has no `react-popper` entry, and that the production bundle contains no Popper code. Floating UI is now a shared `floating-ui.react-dom` chunk. The historical `agents.d/research` bundle comparison still lists `@popperjs/core` as a past measurement.
- **Unchanged overflow limit.** Like Popper's default `preventOverflow`, `shift` corrects only the main axis. In the narrow test viewport the 400px demo player callout extends past the right edge when neither `right` nor `left` fits.
- **Visual evidence.** Added the `demo-party-callout` and `demo-player-callout` fixtures to the `captureVisualEvidence` library (`0be896913`) as durable entries, not one-off captures. Each fixture fails if its callout heading is missing, so a changed demo sequence cannot photograph the wrong frame. Captured Before at `1abe9381b` with the fixture cherry-picked, and After at `e1cddb403`. The captures are posted on [#3498](https://github.com/robertfmurdock/Coupling/issues/3498).
- **Closeout review.** `Placement.side` now returns the wrapper's typed `Side` rather than a string, so `CouplingPopUp` matches on `Side` values. No inbound links referenced the card.
- **Closeout corrections.** A protocol review found gaps that were then fixed:
  - The feature flow now names `useCouplingPopUpPosition` as the owner of the shared positioning.
  - The demo scenario had asserted in setup. It is now two scenarios: the party callout pointing at the name field, and the callout moving to the next highlighted element.
  - The shared hook gained browser evidence. `contributorMenuStaysBesideItsTriggerWhenItsContainerScrolls` fails without `autoUpdate`. `dismissingTheContributorMenuStopsTrackingItsTrigger` fails when the `autoUpdate` cleanup is discarded; it observes scroll listeners on a test-owned container. Observers for element resizing are not observed directly; the scroll-listener check stands in for the shared cleanup path.
- **Guidance consulted at closeout.** Tests were reviewed with the upstream `testmints` skill, now installed. Modern Web Guidance was consulted from the GoogleChrome repository's guides; the skill's `npx` search and retrieve workflow did not run here. Its overlay guidance recommends `popover` with CSS anchor positioning and `position-try-fallbacks` over script coordinates. It also lists anchor positioning as unsupported in Firefox and recommends a script fallback behind `@supports`, so Floating UI remains appropriate for now. Moving these surfaces to native popovers and anchor positioning would be a separate card if wanted. The placement and appearance changes would need maintainer approval.
- **Visual evidence timing.** The demo change was not recognized as visible until the slice 2 browser test failed on React Popper, so no captures were taken before editing. The Before captures on #3498 came afterwards from `1abe9381b`, the last revision on Popper, using the same fixture code.
