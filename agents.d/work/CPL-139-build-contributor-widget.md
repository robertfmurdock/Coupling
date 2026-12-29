# CPL-139 — Show the latest commit’s contributors as player cards in the build panel

**Work card protocol: 4**

## Time

**Started:** 2026-12-29 14:57 EST (local clock).

**Initial estimate (2026-12-29, low confidence):** 1 day.

Allow for Kotlin builds and a local Dashboard browser trial. [CPL-131](../work_completed/CPL-131-current-pairs-widget.md)
established card rendering in a full panel. The main uncertainty is fitting
recognizable cards into a build panel under its asset and space limits.

**Revised remaining-work estimate (2026-12-29, low confidence):** 3 days.

Includes a party-scoped contribution lookup and a multi-panel trial.
Waiting for [Dashboard #134](https://github.com/robertfmurdock/ze-great-dashboard/issues/134)
could extend elapsed time. The main uncertainty is how stored contributions
map to individual commits.

## Visual evidence

[Native panels and blocked preview](https://github.com/robertfmurdock/Coupling/issues/3560#issuecomment-8198621990)
and the [standalone renderer](https://github.com/robertfmurdock/Coupling/issues/3560#issuecomment-8198843261)
use synthetic data. Keep the issue open for portrait captures in Dashboard.

## Feature Flow

A teammate looking at several builds for one party should see the players
who contributed to each build’s own head commit.

1. Show Dashboard’s reported author and ordered co-authors immediately.
   Use `transfer: [headSha, author, coAuthors]` and an exact panel grant
   with `share_reads: true` for the preview.
2. Share one scheduled GraphQL `playerList` read across approved widgets
   for the same party on the same board. Use Dashboard’s `watch` with an
   identical request body independent of the build. Keep credentials in
   the host and keep different parties and access scopes separate.
3. When a SHA is available, each widget independently calls `request` once
   for the configured party’s contribution for that SHA. Roster refreshes
   never repeat this lookup. Ignore replies for a superseded commit.
4. Prefer the matched contribution’s nonempty participant list, even when
   it differs from Dashboard’s names. Resolve participants to player cards
   using Coupling’s identity mapping. If the SHA or contribution is missing,
   empty or unavailable, use Dashboard’s reported contributors instead.
   Match fallback names only when unique, preserving roles, order and repeats.
   Keep names readable while waiting for players or when a match fails.
   Never expose participant emails on the board.

The [opt-in package](../../client/widget/README.md#build-contributors-preview-pending-dashboard-image-support)
depends on Dashboard’s `ENABLE_PRERELEASE_FEATURES` gate and an explicit
board selection and grants. With preview off the native build remains.
Coupling does not activate the module or change the team board. Live
adoption and promotion are outside this card.

## Plan

1. Resume when [Dashboard #135](https://github.com/robertfmurdock/ze-great-dashboard/issues/135)
   supports approved image origins on transfers. Adapt the grant example
   to the released contract. Keep regular PlayerCard portraits.
2. Replace the test-only image-free manifest in
   [the build fixture](../../client/widget/contributors.test.mjs)
   with the full package and reviewed fixture image approval. Run
   `./gradlew :client:testCurrentPairsWidget`. Check portrait and overlay
   decoding in the real frame, denied images, long names, status visibility
   and constrained layouts. Keep the shared-read and replacement checks.
3. Capture the integrated result and finish the closeout review.

## Execution Log

RoB clarified that build widgets should share the party roster and prefer
commit-specific contribution data. This supersedes matching by display
name as the primary source. Dashboard #134 tracks the missing SHA.

2026-12-29 — Dashboard 0.51.0 includes DASH-169 and DASH-170, resolving
the upstream prerequisite. The existing names-only grant cannot supply a SHA.

2026-12-29 — Updated Dashboard Tools, Client and AWS together to 0.51.0.
The installed Tools build example exercised a shared roster alongside a
failed lookup in Chromium. It uses a fixture service and a single panel.
The current board and its grants remain unchanged.

[Digger input mapping](../../cli/src/commonMain/kotlin/com/zegreatrob/coupling/cli/party/ContributionInput.kt)
uses the **last** commit for `hash` and the first for the ID. Participants
can cover the whole contribution. [CI](../../.github/workflows/main.yml)
uploads it after the release step. A one-time lookup during the build can
therefore keep Dashboard’s credits until the widget mounts again.

2026-12-29 — `Party.contributionReportByHash(input: {hash: $hash})` now
uses the party partition and exact last commit. Select `contributors { playerId }`.
The read-only SDK scenario distinguishes a hit, first commit miss, blank
input and inaccessible party in one operation. DynamoDB filters after
reading the partition, so a lookup still costs a party history read.

2026-12-29 — The local draft uses Apollo queries, the shared card and an
independently hosted module package. Dashboard Tools 0.51.0 rejected its
image declaration before mounting. Without the declaration the host shared
one roster across two SHAs. A replacement commit superseded an outstanding
lookup, GraphQL failure preserved reported credits, and a names-only transfer
kept both roles after a denied roster. Chromium blocked portraits and artwork.
At 390 × 844 the host reported insufficient room. The restored portrait
contract reproduces the host rejection. No renderer or grants shipped.

Current Pairs uses a publisher page. Build transfers require a module.
The shared CDN script response lacked CORS permission for an opaque
origin, so the draft builds a portable directory for a reviewed HTTPS
origin. Confirm origin and headers before any future hosted adoption.

2026-12-29 — RoB approved retaining the implementation without activating
it. The module and tests now live in the client. The local patch is obsolete.
The Kotlin export initially brought the renderer into the main bundle.
Vite now treats the re-export as side-effect free, and the package test
checks the emitted scripts for unintended imports. The standalone fixture
decoded both portrait paths and the overlay, then verified unsubscribe.
This local evidence does not resolve the Dashboard restriction.
