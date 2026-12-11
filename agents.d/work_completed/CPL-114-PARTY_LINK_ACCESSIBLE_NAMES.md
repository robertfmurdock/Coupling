# CPL-114 — Identify party links by party name

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 4 hours. Covers the party
card's accessible link name, component and keyboard test updates, and validation.
The main uncertainty is how the name should combine the party name with the
home-page purpose across the card's existing uses.

**Started:** approximately 2026-12-11 08:53 EST. **Completion:** approximately
09:02 EST on the same day, on integration of this slice. **Elapsed:** about
9 minutes. **Focused:** about 9 minutes, including validation and review. The
small scope and existing component coverage made the work shorter than estimated.

## Goal and constraints

Let someone navigating the party list by accessible link names distinguish
which party each link opens. Currently every navigable party card exposes
“Party Home Page” while its visible card content is hidden from accessibility
APIs. Preserve destinations, visual appearance, and static unsaved previews.

## Feature Flow

Party list or saved configuration → `PartyCard` link → accessible name identifies
the party and destination → the existing link opens that party's current pairs.
Unsaved previews remain noninteractive.

## Outcome and closeout review

The client party list and saved configuration reuse
[`PartyCard`](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/party/PartyCard.kt),
which supplies the party's name and current-pairs route to a native link. New
configuration previews reuse the card without a link. The hidden label now reads
as a natural phrase; the visible card and route remain unchanged.

- The shared [`partyListShowsOwnedParties` and `partyCardNavigatesToItsPartyPage`](../../e2e/src/sharedE2eTest/kotlin/com/zegreatrob/coupling/e2e/test/PartyAndPinConfigE2ETest.kt)
  scenarios find distinct parties by link name and navigate to the selected party.
- [`partyLinksIdentifyTheirPartyAndDestination`](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/party/PartyConfigTest.kt)
  checks two names and routes and the unnamed fallback. The former generic name
  escaped the existing route-only assertion; this scenario fails on that regression.
  The same file retains saved-card and static-preview composition checks.
- [`partyHeaderPlacesPartyNavigationBeforeUtilitiesAndInformation`](../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/PageKeyboardOrderTest.kt)
  retains simulated keyboard-order evidence using the new name.

Whole-change production design, Testmints and testing reviews, and Modern Web
Guidance found no further in-scope refactor. The native link and visually hidden
text follow the guidance; no visible change was intended. Spoken screen-reader
output was not directly observed.

## Execution Log

- Identified during [CPL-113](../work_completed/CPL-113-USER_FACING_E2E_READS.md): the shared
  party-list test cannot distinguish its owned parties by accessible link name.
- The link now says the party name followed by “home page”; missing or blank names
  fall back to the party ID. The component regression test failed on the former
  generic name. Shared list and navigation checks use the new accessible names.
  Spoken screen-reader output has not been directly observed.
