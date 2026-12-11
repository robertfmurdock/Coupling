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

1. Finish inventorying browser dependencies, redirects, DNS and deployed mappings;
   check Chrome's built paths and client-dependent certificate selection.
2. Establish provider renewal and migration plans, assess remaining transport
   recommendations, and assign decisions and follow-ups. The known AWS blocker
   is owned by [CPL-119](CPL-119-CHROME-TRUST-MIGRATION.md), and browser
   dependencies by [CPL-120](CPL-120-BROWSER-DEPENDENCY-TRUST.md).
3. Complete the acceptance evidence and closeout review; leave this card open
   until the remaining provider and browser-path questions have dispositions.

## Findings so far — 2026-12-11

[Google](https://blog.google/security/keeping-https-connections-safe-in-chrome/)
still states that Chrome intends to distrust CA keys using ECDSA P-256 on
March 15, 2027. The leaf key is a separate recommendation, not the trigger.

SNI OpenSSL handshakes on December 11 currently verify successfully, but the
following paths are **affected** by that announced policy. Each served a
P-256 leaf and Amazon ECDSA 256 M04 intermediate (P-256), followed by Amazon
Root CA 3 (P-256, cross-signed by RSA Starfield). OpenSSL built to the locally
trusted Amazon Root CA 3; the cross-sign does not eliminate the P-256 CA keys.
The three REST domains terminate at regional API Gateway; the socket and asset
names terminate at CloudFront. AWS ACM issues and renews their certificates;
the Coupling maintainer owns attachment and DNS configuration.

| Hostnames | Caller and attached ACM certificate |
| --- | --- |
| `coupling.zegreatrob.com` and `assets.zegreatrob.com` | Browser navigation, API, CLI and shared assets; `*.zegreatrob.com` |
| `sandbox.coupling.zegreatrob.com`, `prerelease.coupling.zegreatrob.com`, `socket.coupling.zegreatrob.com` | Browser, API and live updates; `*.coupling.zegreatrob.com` |
| `socket.sandbox.coupling.zegreatrob.com` | Browser live updates; `*.sandbox.coupling.zegreatrob.com` |
| `socket.prerelease.coupling.zegreatrob.com` | Browser live updates; `*.prerelease.coupling.zegreatrob.com` |

Read-only API Gateway and CloudFront inventories confirmed these attachments;
the production page names the asset, socket and Auth0 hosts. ACM reports the
four wildcard certificates Amazon-issued, renewal eligible and expiring April
15, 2027. For `*.zegreatrob.com`, the last renewal succeeded with DNS
validation. DNS ownership is external to Route 53 in this account: the hosted
zone list was empty. ACM [randomly assigns intermediates](https://docs.aws.amazon.com/acm/latest/userguide/acm-certificate-characteristics.html),
so renewal eligibility alone does not establish a compliant future path.

The Auth0 tenant `zegreatrob.us.auth0.com` currently presents a P-256 leaf,
Let's Encrypt YE1 and Root YE intermediates (both P-384), and ISRG Root X2
(P-384, cross-signed by RSA ISRG Root X1). OpenSSL verified to X2. This
observed path is clear of P-256 CA keys; Auth0 owns issuance and renewal.
Sign-in depends on this host. Chrome's own path and other certificate choices
remain to be checked.

The production HTML also loads `esm.sh`, `cdnjs.cloudflare.com`,
`fonts.googleapis.com`, `fonts.gstatic.com`, `kit.fontawesome.com`, and
`www.googletagmanager.com`. Their sampled SNI chains each used P-256 Google
Trust Services WE1 or WE2 intermediates, so the observed paths are affected;
providers own these certificates. `esm.sh` supplies the application's module
imports, making its continuity material to loading the app. `cdn.jsdelivr.net`
used a sampled RSA leaf, RSA-4096 intermediate and RSA-4096 GlobalSign Root
R46. These are sampled paths, not guarantees of alternate certificate selection,
hostname coverage or future renewal. Confirm providers' migration timelines and
recheck by January 15, 2027, leaving time to replace critical dependencies.

All seven Coupling-owned host probes and the Auth0 probe negotiated
`X25519MLKEM768` with this OpenSSL client. This is observed negotiation, not
proof of every browser's choice. The managed CloudFront-to-API Gateway hop
remains unobserved; [transport findings](../context/POST_QUANTUM_TRANSPORT.md)
and [CPL-79](../work_completed/CPL-79-JVM_CLI_HYBRID_TLS.md) retain the
earlier distinctions and JVM disposition.

## Execution log

- 2026-12-04. Chrome’s announcement makes CA-path verification the priority.
  CPL-77’s leaf-key and hybrid negotiation observations provide a starting
  inventory for the other recommendations.
- 2026-12-11. Live probes found affected AWS and third-party issuer paths;
  opened CPL-119 for AWS trust migration and CPL-120 for browser dependencies.
  The assessment remains open for provider continuity and remaining path evidence.
