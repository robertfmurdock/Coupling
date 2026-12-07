# CPL-90 — Review how the running client version reaches the About page

**Work card protocol: 3**

## Goal and constraints

Apply the [closeout review](../context/WORK_CHECKLIST.md#closeout-review) to
[CPL-85 — Show the running client release version](../work_completed/CPL-85-CLIENT_RELEASE_VERSION_VISIBILITY.md).
Publish the component map and test walkthrough on this card and preserve the
archived delivery record. Review the existing version contract and fix concrete
gaps within it. Give a distinct product or architecture change its own follow-up.
Use existing publication and visual evidence for the shipped behavior.

## Feature Flow

A user opens About to identify the client they are running. Start at the
About page and follow its version label back through `AboutPage`,
`ClientConfig`, and the browser's `window.clientVersion`. Identify where
client log capture reads the same value and where a missing value becomes
`unknown`. Trace how the served index gets that value from Vite and how Gradle
uses the project version to control the build input and release-only upload.
Include the shared About frame's demo caller and its omitted version label.

## Acceptance Evidence

- A component map links the meaningful changes to their delivery diffs and
  current owners. Distinguish what CPL-85 introduced, moved, and changed in
  place, and identify reused components at the handoffs. Show how the browser
  receives the version and how the build and publication tasks agree on it.
  Include the publication guard and the removal of the redundant cache rule
  recorded after the original closeout.
- A test walkthrough starts with the user's About-page question and follows the
  same path inward. Read the assertions and link to exact named examples in
  `AboutPageTest`, `AboutPageContentTest`, and `ClientReleaseVersionTest` where
  they support the story. Establish where the config handoff, label omission,
  and release versus development mapping are exercised. Identify what evidence
  supports the missing-version fallback.
- Tie the recorded 1.1.974 published index, the version-switch and cache
  exercise, and the built-index guard to the claims each supports. Record any
  consequential gap and its disposition, especially if no check spans the
  built index and the rendered label.

## Plan

1. Trace CPL-85's delivery commits and the current build, publication, and
   browser wiring. Draft the component map with a small diagram showing how
   the About label and publication path share the version.
2. Walk the About-page question through the existing tests and delivery
   evidence. Review the assertions with the Testmints skill and assess build
   ownership and task wiring with the Gradle best-practices skill.
3. Resolve warranted in-scope findings through normal delivery slices. Refresh
   the map and walkthrough after any fixes, then archive this card as the
   finished example.

## Execution Log

- Selected CPL-85 because a single visible label depends on browser
  configuration, build inputs, and publication agreeing on the version.
  The recorded cache exercise and release evidence give the review concrete
  examples beyond the browser and component tests.
