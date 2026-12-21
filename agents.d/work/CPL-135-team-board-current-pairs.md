# CPL-135 — Show live Current Pairs on the ze-great-team board

**Work card protocol: 4**

## Time

**Started:** 2026-12-21 at approximately 16:16 EST (local clock).

**Initial estimate (2026-12-21, low confidence):** 1 day.

[CPL-131](CPL-131-current-pairs-widget.md) provides the widget and local
gallery. Allow time for packaging, a local rehearsal and hosted verification.
The largest uncertainty is whether the existing board can safely serve the
intended audience. Owner decisions and deployment may extend elapsed time.

## Goal and constraints

Let approved team members see the intended party’s current rotation on
the real [board](../../deploy/dashboard/board.yaml). Preserve the GitHub
panels and their access. CPL-131 owns widget presentation and local trials.
This card owns the board configuration, deployment wiring and hosted proof.

The existing approval for all authenticated viewers covered an unconfigured
panel. Review who may use the underlying GraphQL credential, including
access to emails and history beyond what the panel displays. If that
audience is too broad, agree on a restricted board before enabling reads.

## Feature flow

1. A viewer signs in. Dashboard enforces the independently approved viewer
   policy before allowing access to the board and its request proxy.
2. Today the 5×2 panel pins prerelease 1.1.1068 with `resource: unconfigured`.
   Replace it with the selected production release’s generated manifest,
   page and security policy pins, production endpoint and approved party ID.
   Keep Dashboard’s widget preview requirement separate from Coupling’s
   already promoted publisher page.
3. The operator supplies the matching grant independently of board YAML.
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

## Plan

1. Record and commit the start time. Confirm the party, audience and
   suitable published widget version with RoB before connecting real data.
2. Update the board pins and resource. Review the viewer policy and its
   [approval](../../deploy/dashboard/build.gradle.kts) separately. Keep
   an ungranted board safe to ship.
3. Verify the pinned Dashboard AWS package supports all five grant fields.
   Wire the operator inputs and use the same composed template for dry
   runs and deployment. Rehearse allowed and denied reads locally.
4. Obtain push and release approval. Give the owner exact CloudShell
   commands for cloud changes and rollback. Verify read-only after the
   owner deploys, then record the hosted result.

## Execution log

2026-12-21 — Split hosted adoption from CPL-131 after gallery review.
Planning only. The real party, viewer authorization and deployment are pending.
