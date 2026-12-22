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
2. The 5×2 panel pins production 1.1.1083 and the approved party.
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

## Plan

1. Verify the approved page renders its unavailable state with the secret
   empty. The owner can then populate the existing secret and
   [redeploy Dashboard](../../deploy/dashboard/README.md).
2. Verify the hosted panel, proxy denial, refresh, other panels and layout.
   Record the deployed revision and redacted evidence before closeout.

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
