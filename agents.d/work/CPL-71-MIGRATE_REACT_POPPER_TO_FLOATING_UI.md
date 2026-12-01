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

1. **Assignment action popover.** Migrate the hook and anchor refs in `PairAssignmentBoard`. This surface has no arrow and can ship independently. Exercise opening the action from its trigger, keeping the portaled button aligned on scroll and within the viewport near an edge, and invoking the same action from the keyboard.
2. **Contribution menu and demo callouts.** Migrate both consumers of `CouplingPopUp` together so the shared renderer takes Floating UI’s positioning output directly. In the same slice, remove React Popper from both Gradle modules and the dependency BOM, remove the style adapter, and update the JS lockfile through the existing Gradle workflow if dependency resolution changes it. Check for direct Popper core and npm declarations made obsolete by the migration and remove those whose callers are gone.

## Acceptance evidence

- Run the existing assignment and contribution interaction tests. Use focused browser coverage for geometry, since a DOM-only test cannot establish rendered placement. Check an open popup after scrolling or resizing and one near an edge where it must reposition. A missing update should leave the popup at stale coordinates, and missing overflow handling should push it outside the viewport.
- Exercise the contribution menu at its preferred placement and at an edge, and the demo callouts across their placement changes. Check that the arrow stays on the edge facing the trigger, including when the resolved placement differs from the requested one. A regression would leave the arrow on the old edge or detached from the trigger.
- Verify the client’s resolved dependencies and production build no longer require `kotlin-react-popper` or React Popper. Run `./gradlew check` for each slice under the [work-card delivery protocol](../context/WORK_CHECKLIST.md).
