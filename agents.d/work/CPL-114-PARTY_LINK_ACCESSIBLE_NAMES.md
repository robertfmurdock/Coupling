# CPL-114 — Identify party links by party name

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 4 hours. Covers the party
card's accessible link name, component and keyboard test updates, and validation.
The main uncertainty is how the name should combine the party name with the
home-page purpose across the card's existing uses.

## Goal and constraints

Let someone navigating the party list by accessible link names distinguish
which party each link opens. Currently every navigable party card exposes
“Party Home Page” while its visible card content is hidden from accessibility
APIs. Preserve destinations, visual appearance, and static unsaved previews.

## Feature Flow

Party list or saved configuration → `PartyCard` link → accessible name identifies
the party and destination → the existing link opens that party's current pairs.
Unsaved previews remain noninteractive.

## Plan and acceptance evidence

1. Review the party card's uses and choose a concise name that includes the
   party and purpose. Cover two distinct parties and the existing destinations
   at the component/router boundary; retain the static-preview evidence.
2. Update any keyboard or shared E2E checks that rely on the old generic name.
   Validate the rendered accessible structure and follow the normal full-suite
   and closeout gates.

## Execution Log

- Identified during [CPL-113](../work_completed/CPL-113-USER_FACING_E2E_READS.md): the shared
  party-list test cannot distinguish its owned parties by accessible link name.
