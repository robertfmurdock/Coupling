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

**Completed:** 2026-12-29 about 16:44 EST on local master (30551dc7d).
Elapsed about 1 h 47 min from the recorded start, including about an hour
waiting for Dashboard image support. Session activity, local clock and
Git history suggest roughly 35–55 minutes of focused work including
overlapping agent work and review. Discovery and unattended waits make
that range uncertain. Reusing report identity mapping and the existing
widget harness saved most of the estimated implementation time.

**Size revision:** 2026-12-29 around 16:50–16:54 EST, about four
additional elapsed minutes and a few focused minutes by session activity.
Total elapsed about two hours including the gap after initial closeout.
Combined focused effort roughly 40–60 minutes.

**Placement revision:** 2026-12-29 about 18:00–18:05 EST by session
activity, following a gap of about an hour awaiting Dashboard support.
Roughly 3 h 8 min elapsed overall and 45–65 minutes focused, including
the earlier work and a few minutes for placement.

**Label revision:** 2026-12-29 around 18:07–18:10 EST by session activity.
Total elapsed about 3 h 13 min, roughly 45–70 minutes focused including
layout measurements and review.

**Compact row revision:** 2026-12-29 about 18:54–19:06 EST by session
activity. About 4 h 9 min elapsed overall, including a 45-minute gap
before this revision and several minutes for package availability.
Roughly 50–75 focused minutes overall including the new fixture and review.

**Compact checks revision:** 2026-12-29 about 20:44–20:59 EST by session
activity. About 6 hours elapsed overall, including the gap of roughly
95 minutes after the previous revision and the release wait. Roughly
60–85 focused minutes including the new layout trials and review.

**Card spacing revision:** 2026-12-29 about 21:04–21:10 EST by session
activity. Roughly 6 h 13 min elapsed overall, including the few minutes
between requests, and 65–90 focused minutes including visual review.

## Visual evidence

[Native panels and blocked preview](https://github.com/robertfmurdock/Coupling/issues/3560#issuecomment-8198621990)
and the [standalone renderer](https://github.com/robertfmurdock/Coupling/issues/3560#issuecomment-8198843261)
use synthetic data. See [the integrated captures](https://github.com/robertfmurdock/Coupling/issues/3560#issuecomment-8200855928).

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

The [opt-in package](../../client/widget/README.md#build-contributors-preview)
depends on Dashboard’s `ENABLE_PRERELEASE_FEATURES` gate and an explicit
board selection and grants. With preview off the native build remains.
Coupling does not activate the module or change the team board. Live
adoption and promotion are outside this card.

## Outcome

The opt-in package uses Dashboard 0.53.3 to place cards beside status
with per-panel image approval. Select the status to see reported names.
Failed portraits retain names and roles. A late contribution needs a
remount and very small panels can show a host space warning.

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

2026-12-29 — Dashboard 0.52.0 resolves [#135](https://github.com/robertfmurdock/ze-great-dashboard/issues/135).
The full package rendered both portrait paths and the overlay in a build.
An adjacent panel sharing the roster lacked image approval and initially
showed a broken image. The widget now keeps the name and role on image
failure. Only the synthetic build grant opts in. The narrow host retains
build status and reports insufficient space.

2026-12-29 — Reopened at about 16:50 EST at RoB’s request to match
the smaller player cards on the contribution list. The browser measured
68px portraits before the change. The widget now uses size 30, as in
[ContributionCardHeader](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/contribution/ContributionCardHeader.kt).
The role label keeps its own font size and the credits wrap naturally.

2026-12-29 — Reopened after [Dashboard #136](https://github.com/robertfmurdock/ze-great-dashboard/issues/136).
The [generated example](../../client/widget/contributors.mjs) moves the
native names action to status and asks for the adjacent widget column.
The host controls stacking and space warnings. No grant changes are needed.
The browser fixture verifies one names action on status, the location of
the frame in the 6×10 example, and keyboard access to names without a
frame at 2×4 in a 1280×720 viewport. This checks the team panel’s grid
dimensions with fixture data, not a deployed board.

2026-12-29 — Reopened to remove repeated Contributor labels. At 1280×720
the 195×173px fixture panel had 172×61px free below status. Dashboard
0.53.0 measured a 495×174px minimum there and 309×202px beside status.
The host checks the block before mounting the frame, independently of
card content. Measurements depend on font size and panel layout.

2026-12-29 — Reopened after the compact row change for Dashboard #136.
The 0.53.0 compact fixture never mounted the widget. Dashboard 0.53.1
uses the same settings and grants. At 1280×720 two contributor portraits
fit in one status row in a 2×4 panel. At 1280×420 the frame is removed
and the status still opens the reported names. A separate local trial
with the team build’s Gradle and Deploy Dashboard check names displayed
the checks without a widget. [Dashboard’s layout rule](https://github.com/robertfmurdock/ze-great-dashboard/blob/4c644c8c1962c6876022132621bcf9d9497f2965/packages/client/src/build-detail.ts#L43-L48)
excludes panels with a check report from the compact layout. Keep that
limitation in mind before changing a board.

2026-12-29 — Reopened for [DASH-176](https://github.com/robertfmurdock/ze-great-dashboard/commit/b6cdbae4ae7244ed81ecdf200884044b3eea9cb9).
With checks visible the 0.53.1 host did not mount the frame at 2×4.
In a compact frame without checks, the fallback roles took 17px of the
44px height and cropped both cards. The widget now omits the visible
role above a portrait in short frames. The list item still identifies
the role, as do the status popover and text-only fallback.

The 0.53.3 [package example](../../client/widget/contributors.mjs) uses a
2×5 compact panel and the shorter label Players. At 1280×720 with synthetic
checks, duration and a test count, the second check required scrolling
at 2×4 for a fresh run. Longer age text displaced the cards. Both examples
fit without scrolling at 2×5 compact. The team board is unchanged.

2026-12-29 — Reopened to match the spacing and angles of the contribution
list. [TiltedPlayerList](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/TiltedPlayerList.kt)
and the widget now share TiltedCards. It passes angles from −8° to +8°
to PlayerCard and keeps a single item upright. Credits retain their order
including unmatched names. Short frames reduce the group’s font size to
fit the rotated corners. Full-height cards retain their original size.

## Closeout review

With preview off, the [native fixture](../../client/widget/contributors.test.mjs)
shows the build and mounts no frame. With preview on, an operator still
has to host the package, configure the panel and grant access. No promotion,
live configuration, publication or credential changes are included.

- **Package and host.** [Gradle](../../client/build.gradle.kts) runs the
  [packager](../../client/widget/contributors.mjs) over a separate
  [Vite graph](../../client/vite/vite.config.mjs). Package assertions check
  module pins, absent image approval and isolation from Current Pairs and
  the app. The Chromium fixture mounts the package in Dashboard Tools.
  Two builds make distinct SHA requests and one shared read. Refresh
  updates both without repeating lookups. A new SHA aborts a pending
  request. GraphQL failure and denied roster access retain reported names.
  Only the approved panel decodes both portraits and the overlay.
- **Client.** The [entry](../../client/src/jsMain/javascript/contributors.mjs)
  mounts [ContributorsWidget](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/ContributorsWidget.kt).
  It watches the roster, requests IDs once and unsubscribes on unmount.
  It reuses PlayerCard. Only Current Pairs uses the [scale calculation](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/DashboardCardScale.kt)
  after the size revision. The 2×4 fixture checks both card rectangles,
  their placement beside status, and keyboard access to the second check.
  The 2×5 example checks fallback roles, unclipped cards, footer text
  and both checks without scrolling. The wide and compact cases check
  the opposing angles, adjacent edges and full card bounds. The host test
  measures the unrotated portrait
  width for both contribution and reported credits. It checks that recorded
  credits have accessible names without a repeated visible role and that
  reported credits still show Author and Co-author. [BuildCreditsTest](../../client/src/jsTest/kotlin/com/zegreatrob/coupling/client/BuildCreditsTest.kt)
  distinguishes two Sams by ID, keeps unknown participants unnamed in
  partial matches and checks unique names, repeats and missing authors.
- **SDK and GraphQL.** [Apollo operations](../../client/src/commonMain/graphql/queries.graphql)
  use the [Dashboard adapter](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/DashboardQueryDispatcher.kt)
  to send the party ID and, only for contributors, the hash.
  [SdkSecretTest](../../sdk/src/commonTest/kotlin/com/zegreatrob/coupling/sdk/SdkSecretTest.kt)
  exercises the real service separately from the synthetic browser replies.
  `readOnlySeesOnlyItsOwnPartyContributorsForTheLastCommit` finds the older
  matching record, misses its first commit, rejects blank input and
  cannot read the same hash in another party.
- **Query and repository.** The [resolver](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/entity/contribution/PartyContributionReportResolver.kt)
  passes party and hash to the existing [report query](../../server/actionz/src/jsMain/kotlin/com/zegreatrob/coupling/server/action/contribution/PartyContributionQuery.kt).
  The cache keys on all query parameters. [DynamoDB](../../libraries/repository/dynamo/src/jsMain/kotlin/com/zegreatrob/coupling/repository/dynamo/DynamoContributionRepository.kt)
  filters the party partition before the existing participant mapping.

The whole-change architecture, style, Gradle and TestMints reviews kept
one report path and separate tests for identity, authorization and host
behavior. The browser and Modern Web Guidance reviews led to named list
items and readable credits on portrait failure. The final fixture removes
the temporary image-free manifest. Live hosting, redirects and third-party
image delivery remain unverified.

## Retro

I would keep the shared roster and independent lookups. The two-panel
trial caught a real distinction between sharing data and sharing image
permission. I should have tried the complete manifest in the host first.
The local package gives operators a way to review exactly what they would
serve. The compact version trades smaller printed names for
more room for contributors. Only fallback roles need visible labels.
Sharing the tilt calculation preserved the order of mixed credits without
having to invent players for unmatched names. The 2×4 trial makes both screen size and visible checks relevant. Verify
the target display before changing the board. Decide where to host it and which
portrait providers the board’s viewers can trust.
