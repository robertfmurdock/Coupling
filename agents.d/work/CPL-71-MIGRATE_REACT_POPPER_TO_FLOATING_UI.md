# CPL-71 — Migrate React Popper to Floating UI

**Work card protocol: 2**

## Goal

Use `org.jetbrains.kotlin-wrappers:kotlin-floating-ui-react-dom` from the existing Wrappers BOM for the assignment action popover, contribution menu, and demo callouts. Remove the separately versioned React Popper binding and the `PopperInstance.styleFor` adapter that bridges its obsolete CSS type. Keep each surface’s existing triggers, dismissal and focus behavior, preferred placement, positioning strategy, and appearance.

## Positioning flow

```text
Existing trigger and visibility state
    → reference and floating element refs + placement options
    → useFloating with the middleware that preserves current behavior
    → floatingStyles on the popup + resolved placement and arrow coordinates
    → positioned popup, updated while its elements are mounted
```

The assignment board owns its fixed-position action popover. The contribution menu and demo own their anchors and preferred placements. `CouplingPopUp` renders their shared popup and arrow using the computed styles and resolved placement. Keep the existing arrow markup and styling. Replace the read of `data-popper-placement` and Popper’s arrow styles with the resolved placement and `middlewareData.arrow`, including valid zero coordinates.

React Popper supplies behavior through default modifiers. Check the existing edge behavior and configure the equivalent `flip` and `shift` middleware where needed. Use `offset(10)` for the two callouts that currently request that gap. Wire `autoUpdate` to the elements’ lifecycle so open popups track scrolling and resizing without leaving observers active after dismissal. Use the wrappers’ typed `floatingStyles` directly on the positioned element.

[Kotlin wrapper](https://github.com/JetBrains/kotlin-wrappers/tree/2026.11.5/kotlin-floating-ui-react-dom) · [Popper migration guide](https://floating-ui.com/docs/migration) · [Arrow middleware](https://floating-ui.com/docs/arrow)

## Delivery slices

1. **Assignment action popover.** Shipped; see the execution log.
2. **Contribution menu and demo callouts.** Migrate both consumers of `CouplingPopUp` together so the shared renderer takes Floating UI’s positioning output directly. In the same slice, remove React Popper from both Gradle modules and the dependency BOM, remove the style adapter, and update the JS lockfile through the existing Gradle workflow if dependency resolution changes it. Check for direct Popper core and npm declarations made obsolete by the migration and remove those whose callers are gone.

## Acceptance evidence

- Run the existing assignment and contribution interaction tests. Use focused browser coverage for geometry, since a DOM-only test cannot establish rendered placement. Check an open popup after scrolling or resizing and one near an edge where it must reposition. A missing update should leave the popup at stale coordinates, and missing overflow handling should push it outside the viewport.
- Exercise the contribution menu at its preferred placement and at an edge, and the demo callouts across their placement changes. Check that the arrow stays on the edge facing the trigger, including when the resolved placement differs from the requested one. A regression would leave the arrow on the old edge or detached from the trigger.
- Verify the client’s resolved dependencies and production build no longer require `kotlin-react-popper` or React Popper. Run `./gradlew check` for each slice under the [work-card delivery protocol](../context/WORK_CHECKLIST.md).

## Execution Log

- **Slice 1 — assignment action popover.** `PairAssignmentBoard` positions the portaled action with `useFloating` (`bottom-start`, `fixed`, `flip`, `shift`, `autoUpdate` while mounted) and applies `floatingStyles` directly. New `PageLayoutTest` browser scenarios cover the action following its card when the board scrolls and flipping above and shifting left from a card at the viewport's bottom-right corner. They passed on React Popper before the migration. Removing `autoUpdate`, `flip`, or `shift` in turn made the matching scenario fail with stale or overflowing coordinates. The existing keyboard and click swap tests in `CurrentPairAssignmentsPanelTest` still cover invoking the action.
- **Wrapper gap.** At BOM 2026.11.5, `kotlin-floating-ui-react-dom` has no `flip` binding, and its `ShiftOptions` declares `mainAxis`, `crossAxis` and `limiter` as required. `components/external/floatingui` declares no-argument `flip()` and `shift()` from `@floating-ui/react-dom` to reproduce React Popper's default `flip` and `preventOverflow`. Remove them when the wrapper covers these defaults.
- **Delivery.** Floating UI is bundled rather than added to `cdn.settings.json`. It lands in the route-scoped `PairAssignmentsKt` chunk and imports the CDN React. Bundling avoids a second `@floating-ui/dom` copy, because the wrapper imports `autoUpdate` from that package directly. `kotlinUpgradeYarnLock` added the `@floating-ui/*` packages.
- **E2E flake during the slice 1 gate.** The first `check` failed `PrepareToSpinPageE2ETest.touchDropMovesAnAssignedPinWithoutOpeningItsAction` while waiting for `.current-pair-assignments`. Its diagnostic snapshot was on another test's party (`…-PairAssignmentsPageE2ETest/pairAssignments/new`) and recorded no browser warnings or errors. `cardActionsSwapPlayersAndMovePinsAndPersistAfterReload`, which uses the migrated action, passed. A rerun on the same source passed all 62 E2E tests.
