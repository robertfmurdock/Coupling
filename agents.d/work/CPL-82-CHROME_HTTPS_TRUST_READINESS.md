# CPL-82 — Assess Coupling’s readiness for Chrome’s HTTPS trust change

**Work card protocol: 2**

## Time

**Revised remaining-work estimate (2026-12-08; low confidence): 4 hours.** This
is a current estimate, not an initial estimate. Assumes certificate chains and
provider documentation are accessible and the assessment can use existing
infrastructure. Provider confirmation, permissions or policy changes may add an
unbounded wait. CPL-77’s roughly 4½-hour request-to-closeout interval is an
adjacent transport investigation, not a direct estimate of this assessment. The
earlier remaining-work range is preserved in Git history.

See the [timing evidence](../research/work-card-timing-retrospective.md); the
available intervals are not calibrated forecasts.

**Started:** 2026-12-11 approximately 15:20 -0500.

## Goal and constraints

Determine whether Coupling’s supported browser endpoints will remain trusted
under Chrome’s announced March 15, 2027 policy. The policy targets ECDSA P-256
(`secp256r1`) public keys in the CA path, including intermediates and trust
anchors. Google prefers replacement issuers that meet CNSA 1.0 and separately
recommends moving server keys off P-256 and adopting hybrid
`X25519MLKEM768` key agreement. Track Merkle Tree Certificates (MTCs) for
future post-quantum authentication. Recheck Google’s policy and timing when
the assessment starts. [Chrome Security Team announcement](https://blog.google/security/keeping-https-connections-safe-in-chrome/)

This card owns the assessment and any warranted follow-up cards. Use repository
configuration, existing delivery evidence, read-only AWS inspection through
configured access, and ordinary TLS handshakes. Preserve the supported browser,
SDK, CLI, webhook, OAuth and live-update contracts in any proposed changes.

## Feature flow

- Browser web navigation and asset requests → deployed website and asset
  hostnames → viewer TLS termination. Include redirect hostnames because Chrome
  validates HTTPS before receiving a redirect.
- Browser, SDK, CLI and callbacks → REST custom domains → API Gateway → Lambda.
  Use the deployed custom-domain mappings and certificate attachments.
- Browser live updates → WebSocket hostname → CloudFront viewer → API Gateway
  WebSocket origin. Evaluate Chrome trust at the viewer and record managed
  origin TLS capabilities and ownership for the transport recommendations.
- Browser authentication → provider-hosted endpoints actually used by Coupling.
  Record provider ownership and the effect of a trust failure on sign-in.

Start with [CPL-77](../work_completed/CPL-77-COUPLING_TRANSPORT_CRYPTOGRAPHY.md)
and the [transport inventory](../context/POST_QUANTUM_TRANSPORT.md). The prior
production API and socket P-256 leaf observations inform the server-key review.
Establish CA-path trust from the currently deployed chains. Reuse
[CPL-79](../work_completed/CPL-79-JVM_CLI_HYBRID_TLS.md) for the JVM CLI key-agreement work.

## Acceptance evidence

- Record a dated inventory across deployed stacks and shared resources with
  hostname, caller, TLS termination, certificate and renewal owner, and evidence.
  Reconcile DNS, deployment configuration and available read-only AWS state
  with live observations. For public browser endpoints, use SNI and inspect the
  served chain plus the trust path Chrome can build, including roots omitted
  from the handshake and relevant alternate chains or certificates selected by
  client capabilities. Record leaf and CA public-key algorithms and curves
  separately. Mark each hostname clear, affected or unresolved under the
  announced policy, with the evidence and limits behind that judgment.
- For each affected or materially unresolved hostname, record who can act,
  the earliest practical decision point before March 15, 2027, and what evidence
  would resolve it. Verify current AWS and provider options for compatible
  issuance, certificate attachment, renewal and chain continuity. If access or
  provider confirmation is necessary, identify the exact question and who can
  answer it. A successful handshake in today’s Chrome establishes current
  reachability and trust.
- Record a disposition for server-key migration, hybrid key agreement and MTC
  adoption for relevant Coupling and AWS boundaries. Distinguish observed
  negotiation from advertised support and inference about managed hops. Give
  provider-dependent items an owner and a concrete trigger for reassessment.
- Link a follow-up work card for each independently deliverable action the
  findings justify, or link an existing card that can own it. For a trust
  blocker, give the follow-up a target ahead of the cutoff with time for
  issuance, deployment and recovery. Include affected hostnames, configuration
  ownership, rollout and rollback constraints, and observable acceptance
  criteria for the served CA path, renewal and affected callers. If no follow-up
  is warranted, record the evidence for that outcome. Delivery of linked work
  is outside this assessment’s closeout.

## Plan

0. Record the assessment start before substantial investigation.
1. Confirm Chrome’s announced scope and inventory supported endpoints, deployed
   TLS termination and certificate ownership. Identify access gaps that affect
   the trust decision.
2. Assess Chrome trust first. Verify the live certificate paths and relevant
   provider issuance and renewal options, then assess the transport and
   authentication recommendations using the existing inventory.
3. Record findings and evidence on this card and create or link the warranted
   follow-ups. Close once each finding has a disposition and any deadline risk
   has an explicit owner and next action.

## Execution log

- 2026-12-04. Chrome’s announcement makes CA-path verification the priority.
  CPL-77’s leaf-key and hybrid negotiation observations provide a starting
  inventory for the other recommendations.
