# CPL-135 — Show live Current Pairs on the ze-great-team board

**Work card protocol: 4**

## Time

**Started:** 2026-12-21 at approximately 16:16 EST (local clock).

**Initial estimate (2026-12-21, low confidence):** 1 day.

[CPL-131](../work_completed/CPL-131-current-pairs-widget.md) provides the widget and local
gallery. Allow time for packaging, a local rehearsal and hosted verification.
The largest uncertainty is whether the existing board can safely serve the
intended audience. Owner decisions and deployment may extend elapsed time.

**Revised remaining-work estimate (2026-12-21; low confidence): 2 hours.**

The deployment path works. Allow for pin verification, owner-run admin
approval, deployment and a live rotation check. Waiting for a widget release,
a credential or an observed rotation may extend calendar time.

**Completed:** 2026-12-25 at approximately 22:27 EST, on RoB’s acceptance
in chat after integration on master at about 21:20 EST (local clock,
push and workflow records). Elapsed about 102 hours, including roughly
74 hours between the December 22 review and December 25 verification.
Focused effort across the earlier sessions is unknown. Commit intervals
also include waits for approvals, deployments and related widget work.

## Goal and constraints

Let approved team members see the intended party’s current rotation on
the real [board](../../deploy/dashboard/board.yaml). Preserve the GitHub
panels and their access. CPL-131 owns widget presentation and local trials.
This card owns the board configuration, deployment wiring and hosted proof.

**Deployed baseline.** Current Pairs 1.1.1092 showed the regular PlayerCard portrait.
RoB confirmed the recovery dance before activation and live groups afterward.
All authenticated viewers on the existing audience are approved for read-only
access including emails and rotation history. Preserve the audience, party,
endpoint and credential scope.

[CPL-134](../work_completed/CPL-134-party-access.md) delivered the recovery
dance. [CPL-131](../work_completed/CPL-131-current-pairs-widget.md) delivered
responsive cards and the shared loading screen. The live panel uses regular PlayerCard portraits, immutable versioned
URLs and matching integrity pins.

## Feature flow

1. A viewer signs in. Dashboard enforces the independently approved viewer
   policy before allowing access to the board and its request proxy.
2. The 5×2 panel pins one production release and the approved party.
   The deployed approval follows releases under the reviewed policy.
   The manual baseline remains 1.1.1083.
   Dashboard requires preview features. Coupling serves the publisher
   page with either flag value.
3. Admin bootstrap publishes the reviewed grant independently of board YAML.
   Normal deployment includes the reviewed grant even without a current
   secret version. Only a current version supplies a bearer reference.
   Validate `endpoint`, `resource`, `integrity`, `credential` and `page_origin`.
   The proxy resolves the credential to a dedicated read-only Party Secret
   separately from GitHub credentials. Keep secrets out of Git, browser
   assets, logs and evidence.
4. The publisher page requests the rotation through Dashboard. Approved
   viewers see groups refresh after a saved change. Denied reads clear
   previous names and portraits.

## Acceptance evidence

- Validate the actual board package and composed deployment template
  locally with disposable credentials. Verify production pins against
  served bytes. Check that missing or mismatched grants fail closed.
- Confirm an excluded viewer cannot use the proxy. With an approved viewer,
  verify the hosted 5×2 panel against the intended party and observe a
  normal rotation update without reloading. Check the other panels and
  layout warnings. Record release, board revision and redacted evidence.
- Exercise revocation and recovery locally. Record how the operator can
  disable the grant and restore the previous board. Keep hosted verification
  open until observed.

## Visual evidence

[Desktop and narrow portrait comparison](https://github.com/robertfmurdock/Coupling/issues/3547)
uses synthetic players and local images in the Dashboard host.

## Outcome

RoB accepted [release 1.1.1102](https://github.com/robertfmurdock/Coupling/actions/runs/51883160244).
Current Pairs fits the rotation inside the existing 5×2 slot. Small frames
and large rosters can make long names difficult to read. The laptop
measurements used synthetic players. No production viewport was measured.

## Execution log

2026-12-21 — Split hosted adoption from CPL-131 after gallery review.
Planning only. The real party, viewer authorization and deployment are pending.

2026-12-21 — RoB selected the party in board.yaml and release 1.1.1076.
He approved all authenticated viewers on the existing audience for the
full read-only GraphQL scope, including emails and rotation history.
The viewer fingerprint, GitHub sources and layout remain unchanged.
Verified the published manifest, production HTML and security statement,
inline script hashes and all 18 import map pins. Compared the packaged
board binding with the published example after party substitution.
Dashboard AWS 0.45.2’s packaged authorizer accepted a disposable bearer,
denied each mismatched grant field, missing bearer and removed grant,
then accepted a replacement. No upstream request or hosted proof yet.
The stock template supplies neither widget variable.

2026-12-21 — Board revision 37fb9cdc4. The composed handoff uses an
independent environment variable and a dedicated Secrets Manager reference.
With a disposable credential, the packaged HTTP route and stubbed identity
and upstream returned 401 for an invalid viewer, 200 for an approved read,
403 after grant removal and 200 after restoration. Only the two allowed
calls reached the stub. The composed template changed only the two widget
settings and passed CloudFormation validation. The deploy task graph
includes composition before upload. The dedicated secret and GitHub
environment variable were absent. RoB authorized pushing master for an
ungranted release. Real reads and hosted acceptance remain pending.

2026-12-21 — [Release 1.1.1077](https://github.com/robertfmurdock/Coupling/actions/runs/50902585085)
deployed the ungranted board. The stack artifact matched the local package,
the Lambda environment omitted both widget keys and the signed-out proxy
returned 401. Production 1.1.1076 pins still matched after release.

RoB chose the existing admin and normal deployment levels. Core now
proposes the empty retained secret and the execution role read grant.
The access stack and execution session scope provisioning to that secret.
Local handoff generation and CloudFormation template validation cover
composition. The owner must update access, review the first live addition
and populate the credential before enabling reads. Verify provider
permissions, the change set context and the resulting physical ID there.

2026-12-21 — [Release 1.1.1078](https://github.com/robertfmurdock/Coupling/actions/runs/50907944968)
kept the board ungranted. The owner observed the expected approval warning
and populated GitHub panels. The [first admin run](https://github.com/robertfmurdock/Coupling/actions/runs/50912467114)
failed on CreateSecret and rolled back. After the access update the
[second run](https://github.com/robertfmurdock/Coupling/actions/runs/50915575616)
created the empty secret and scoped the execution role to its ARN.

RoB chose admin CloudFormation over a separate GitHub variable. The local
change makes the GitHub OIDC stack publish the approval and lets normal
deployment inspect version metadata. The existing core stack stays intact.
The new admin update and hosted activation remain pending.

2026-12-21 — [Admin bootstrap](https://github.com/robertfmurdock/Coupling/actions/runs/50933155072)
published the grant and granted metadata access. The secret remained empty.
Dashboard 0.45.3 withheld page approval even with the matching grant.
RoB wants the widget to present its own unavailable state. That requires
both [DASH-48](https://github.com/robertfmurdock/ze-great-dashboard/issues/123)
and retaining the grant during credential setup or rotation in Coupling.

Dashboard 0.46.0 and the existing admin grant produced a local Lambda
template with only the widget grant added. With a stubbed identity and
upstream, the packaged board approved the page while the proxy returned
403 and made zero upstream calls. Withdrawing the grant also removed page
approval. A disposable bearer enabled one successful mock read.

2026-12-21 — [Release 1.1.1083](https://github.com/robertfmurdock/Coupling/actions/runs/50949563201)
deployed Dashboard 0.46.0 with the grant and no bearer. RoB saw the old
white-on-white widget. Advance both pins to Current Pairs 1.1.1083 with
the same party, publisher policy and audience. The owner must approve the
Dashboard infrastructure update before the new board can deploy.
[Dashboard #124](https://github.com/robertfmurdock/ze-great-dashboard/issues/124)
tracks automatic adoption of immutable releases.

2026-12-21 — Board revision 07ee15a6f pinned 1.1.1083. The first
deployment rejected the previous grant. After [admin approval](https://github.com/robertfmurdock/Coupling/actions/runs/50956406962)
the [Dashboard retry](https://github.com/robertfmurdock/Coupling/actions/runs/50956265028)
deployed the matching artifact and passed gateway verification. Signed-out
access returned 401. RoB confirmed readable static fallback text. The
missing dance belongs to CPL-134. Live party reads and rotation refresh
remain unverified.


2026-12-22 — Adapted Dashboard’s production release example to the
Current Pairs publisher page. Locally packaged production 1.1.1085 with
the proposed approval and checked the embedded manifest against the
composed grant. The deployed exact grant remains unchanged. Owner review
of future release trust and the updated security statement is pending.

2026-12-22 — [Admin bootstrap](https://github.com/robertfmurdock/Coupling/actions/runs/51085403697)
published the follow policy matching current-pairs-grant.json.
[Build f79580753](https://github.com/robertfmurdock/Coupling/actions/runs/51100536103)
deployed 1.1.1088 before the responsive promotion. The stack ZIP matched
the running Lambda SHA-256. Rebuilding the board from the deployed grant
digest and served manifest, page, policy and scripts reproduced the entire
packaged board, including GitHub panels. The signed-out widget POST returned
401. No current secret version or Lambda bearer binding was present.

The [promotion build](https://github.com/robertfmurdock/Coupling/actions/runs/51117779316)
at 6c81ae8fc stopped at composeUp when Caddy could not bind host port 443.
Hosted promotion, signed-in presentation, live reads and refresh remain open.

2026-12-22 — [Build 381940967](https://github.com/robertfmurdock/Coupling/actions/runs/51123003941)
superseded the failed run and deployed Dashboard. RoB confirmed the
hosted recovery animation with the secret empty. Secrets Manager still
reported zero versions. Activation and live rotation verification remain.

2026-12-22 — RoB confirmed live pairs on the hosted panel and reported
his missing Gravatar. DashboardPairs requests only ID, name and image URL.
The widget accepts numeric GitHub portraits and overrides PlayerCard's
normal avatar selection. Gravatar would require a revised publisher
disclosure and approval. A saved rotation refresh remains unobserved.

2026-12-22 — RoB approved full PlayerCard for release with either flag
value. Use the same player and rotation fragments, roster overlay and
portrait selection as the regular page. Saved HTTPS images and providers
that can receive raw emails require a new disclosure pin. The approval
proposal changes only that pin. No hosted policy change yet.

2026-12-22 — [Build e0257bf5d](https://github.com/robertfmurdock/Coupling/actions/runs/51174489694)
deployed Current Pairs 1.1.1092. The stack artifact matched the running
Lambda checksum. The grant matched the embedded manifest and the verified
production files reproduced the packaged board. The signed-out widget
POST returned 401. RoB’s signed-in desktop capture showed a player name
and portrait alongside populated GitHub panels. It did not establish
refresh after a saved change or mobile layout.

2026-12-22 — RoB confirmed the board updated quickly after a new spin.
This establishes live refresh. The spin may have coincided with the next
30-second poll. Neither the exact delay nor the revision at the moment
of the spin was measured.

2026-12-22 — RoB requested a transparent backdrop behind each widget
group. The shared component accepts a backdrop color. The regular page
keeps its pale background and pin hover highlight. The widget selects
transparency with either flag value. This requires a new widget release
under the existing disclosure. The short desktop layout is tracked by
[Dashboard #127](https://github.com/robertfmurdock/ze-great-dashboard/issues/127).

2026-12-22 — Replayed the deployed 1.1.1092 manifest in the Dashboard
0.47.2 Chromium test host with six synthetic players in three groups.
The 1720×1440 viewport showed all names, including a long two-word name.
At 1366×768 the roughly 81 px panel left 28 px below its header for an
83 px frame. Scrolling the panel revealed all names. A temporary 12×2
trial left 53 px and still hid names. The existing frame-only assertion
passes in both desktop cases because it misses the host panel boundary.

At 320×568, 390×844 and 430×932 vertical scrolling inside the widget
revealed every name. No horizontal page overflow or visible layout warnings
appeared. This was mobile emulation with synthetic data. GitHub sources
were stubbed. The adjacent Dashboard Updates panel captures matched with
and without Current Pairs at all five sizes. Its signed-in heading clip
remains unconfirmed locally. No board configuration changed.

2026-12-25 — [Build c8d5a8e87](https://github.com/robertfmurdock/Coupling/actions/runs/51854043790)
deployed Dashboard 0.48.2 and Current Pairs 1.1.1101 with board revision
5fb4c7bfc. Verified the release digest against the served manifest, the
publisher page and disclosure against their pins, and all 29 import-map
hashes against served assets.

Replayed the published widget in Chromium with the package test's six
synthetic players, local portraits and stubbed sources. Dashboard 0.48.1
and 0.48.2 gave the frame 269×79 px at 1366×768. The host now exposes
the full frame, but four labels wrap below it even with the alert rail
hidden. IntersectionObserver showed all six at 1720×1440 and only two
on return to laptop size in the same frame. Scrolling reached every label
at 320×568, 390×844 and 430×932. These are local measurements.

Temporary 0.48.2 trials at 1366×768 kept the board positions. At 49%
scale all six fit but the long name was hard to read. A 110 px title
column left a 345×79 px frame where all six labels fit at 65% scale.
The latter requires changes in both Dashboard and Coupling. On 0.48.1
giving Current Pairs one column from Live services at the existing 72%
scale still clipped the long label. No layout or access changes shipped.

2026-12-25 — RoB chose no scrolling within the supplied frame and ruled
out other repository changes. This supersedes the joint title trial.
With `ENABLE_PRERELEASE_FEATURES` on during packaging, Current Pairs
uses the available width, height and size of each group to fit the
rotation on load, resize and refresh. Flag off retains the published
breakpoints. The regular page, disclosure and board are unchanged.

The browser regression first caught four clipped laptop cards and then
a wrapped final card in a 180×65 frame. It checks card intersection through
the host, label bounds, internal overflow and growth after a smaller
rotation. Local Chromium review used six synthetic players at 1366×768,
1720×1440 and phone widths 320, 390 and 430. A separate Dashboard 0.48.2
sweep found no internal overflow across 140 frame sizes. Small frames can
still make long labels hard to read. No hosted preview has been deployed.

2026-12-25 — RoB approved shipping the adaptive sizing in Coupling only.
The release-package test reproduced four clipped laptop cards before
promotion. Removed the preview task, flag check and old breakpoints.
The package test now exercises the same artifact published by release.
The main app, board layout and Dashboard repository remain unchanged.

2026-12-25 — Pushed eb067b768 to master at about 21:20 EST. The build and
Dashboard deployment completed. The served 1.1.1102 manifest matched the
workflow digest. The production HTML, disclosure and 29 script pins
verified. RoB accepted the release after deployment.

## Closeout review

- [Build](../../.github/workflows/main.yml) passes the published version and
  manifest digest to [Dashboard packaging](../../deploy/dashboard/build.gradle.kts).
  [Release verification](../../deploy/dashboard/release.cjs) updates the
  packaged board copy under the approved policy. [Composition](../../deploy/dashboard/compose.cjs)
  checks the audience and grant and adds the separate bearer reference
  only for a current credential. [Composition tests](../../deploy/dashboard/compose.test.cjs)
  cover upgrade, rollback, altered files, changed grants, withdrawal and
  missing credentials. [Operator recovery](../../deploy/dashboard/README.md#withdraw-or-recover)
  remains independent of the widget.
- The [widget](../../client/src/jsMain/kotlin/com/zegreatrob/coupling/client/CurrentPairsWidget.kt)
  sends DashboardPairs through the existing message port, overlays the
  roster and renders shared PlayerCards. [Renderer tests](../../client/widget/current-pairs.test.mjs)
  cover portrait selection, replacement, denial, expiration and recovery.
  [Package tests](../../client/widget/package.test.mjs) exercise the team
  board, including outer clipping, label bounds, overflow, resize and
  a smaller rotation. RoB observed live refresh on the earlier release.
- The whole-change design, test, Gradle and Modern Web Guidance reviews
  found no further changes. Promotion removed temporary packaging and
  old breakpoints. With Coupling’s flag off, the widget still adapts.
  The regular page keeps its original backdrop and sizing.

## Retro

The host fix exposed more height but left too little width for the real
cards. The most useful check was putting the published widget in the team
board and measuring each card through its ancestors. I would start there
next time. That would have exposed the clipping earlier and avoided
considering a change to another panel before testing the widget itself.
