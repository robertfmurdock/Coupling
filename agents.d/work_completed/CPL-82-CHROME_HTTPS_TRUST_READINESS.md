# CPL-82 — Assess Coupling’s readiness for Chrome’s HTTPS trust change

**Work card protocol: 3**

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

**Completed:** 2026-12-11 approximately 15:30 -0500 on master (local
integration; not pushed). **Elapsed:** about 10–15 minutes; **focused:** about
10–15 minutes across the two sessions. Earlier card drafting on December 4–8
is not included in the recorded work start; its focused time is unknown.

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

## Outcome

The currently served AWS paths are affected, as are sampled ECDSA paths for
several browser dependencies. The maintainer owns remediation and confirmation
through [CPL-119](../work/CPL-119-CHROME-TRUST-MIGRATION.md) and
[CPL-120](../work/CPL-120-BROWSER-DEPENDENCY-TRUST.md). Provider guarantees and
actual future browser trust are unresolved; these cards own the decisions and
verification ahead of the deadline. This assessment does not claim that a
replacement has been deployed.

## Findings — 2026-12-11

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

DNS CNAMEs matched the three API Gateway regional domains and four CloudFront
distribution names. API Gateway base-path mappings route each REST hostname to
its corresponding prod, sandbox or prerelease stage. The production CLI
download responds with a redirect from `coupling.zegreatrob.com` to
`assets.zegreatrob.com`; both TLS handshakes matter. `www.zegreatrob.com`
shares the production wildcard and the sampled path was also affected; CPL-119
includes that shared consumer. Default REST endpoints are unsupported and
disabled as recorded in CPL-77; the WebSocket origins remain in use by AWS.

The [Chrome Root Store list](https://chromium.googlesource.com/chromium/src/+/main/net/data/ssl/chrome_root_store/root_store.md)
includes Amazon Root CA 3 and ISRG Root X2, consistent with the roots used by
OpenSSL. The AWS path has a P-256 intermediate regardless of whether a client
terminates at Root CA 3 or follows its cross-sign. An RSA-only TLS 1.2 cipher
probe found no compatible peer certificate on the seven AWS names; this does
not enumerate all clients or edges. Browser automation was unavailable, so
Chrome's actual built path and today's browser reachability were not directly
observed in this assessment. CPL-119 and CPL-120 require those checks during
rollout; do not interpret an OpenSSL verification as a Chrome observation.

The Auth0 tenant `zegreatrob.us.auth0.com` currently presents a P-256 leaf,
Let's Encrypt YE1 and Root YE intermediates (both P-384), and ISRG Root X2
(P-384, cross-signed by RSA ISRG Root X1). OpenSSL verified to X2. This
observed path is clear of P-256 CA keys; Auth0 owns issuance and renewal.
Sign-in depends on this host. Chrome's own path and other certificate choices
remain to be checked. An RSA-only TLS 1.2 probe selected an RSA-2048 leaf and
YR2 intermediate (RSA-2048), Root YR (RSA-4096) and ISRG Root X1 (RSA-4096):
also clear in the sampled path. Auth0 owns continuity; the maintainer should
recheck on certificate renewal or by January 15 under CPL-120.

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

The RSA-only TLS 1.2 probe selected RSA-2048 leaves and WR1/WR2 RSA-2048
intermediates for those six GTS-served hosts, chaining to RSA-4096 GTS Root R1;
these sampled alternatives have no P-256 CA. Selection varies with the client,
so this does not clear the affected ECDSA paths. GTS says it plans to
[revoke its P-256 intermediates](https://developers.google.com/public-key-infrastructure/updates/december2026-ecdsa-intermediate-revocation)
and urges subscribers to replace certificates promptly; failure may precede
the Chrome date. [Cloudflare](https://blog.cloudflare.com/pq-your-domain/)
plans to reissue its managed viewer certificates by January 15, but the exact
ownership and rollout for each third-party hostname is not established.
CPL-120 assigns the maintainer to verify each provider's chain and continuity,
with the provider's certificate operator able to confirm its renewal schedule.

ACM offers RSA-2048, P-256 and P-384 leaf requests; CloudFront documents P-256
and P-384 viewer ECDSA support. API Gateway requires a same-region certificate
and [documents a 2048-bit regional public-key limit](https://docs.aws.amazon.com/apigateway/latest/developerguide/how-to-specify-certificate-for-custom-domain-name.html);
confirm supported algorithms for the exact regional policy before selecting a
leaf. ACM-managed DNS renewal retains the ARN but randomly assigns issuers;
[imported certificates require customer-managed renewal](https://docs.aws.amazon.com/acm/latest/userguide/import-certificate.html).
Neither option establishes future CA-path continuity without issuer evidence.
CPL-119 asks AWS whether existing certificates will be reissued on compatible
chains and whether renewal preserves that property, and asks the DNS owner to
confirm validation access by January 15. AWS can answer issuance and renewal;
the maintainer can select attachments and coordinate DNS. Replacement and
rollback must also account for API Gateway's overlapping-certificate behavior.

All seven Coupling-owned host probes and the Auth0 probe negotiated
`X25519MLKEM768` with this OpenSSL client. This is observed negotiation, not
proof of every browser's choice. The managed CloudFront-to-API Gateway hop
remains unobserved; [transport findings](../context/POST_QUANTUM_TRANSPORT.md)
and [CPL-79](../work_completed/CPL-79-JVM_CLI_HYBRID_TLS.md) retain the
earlier distinctions and JVM disposition.

For server keys, evaluate P-384 or a supported RSA alternative alongside the
CA-path replacement in CPL-119, without assuming leaf rotation fixes the CA
path. API Gateway and CloudFront own supported attachment algorithms; preserve
all callers. CloudFront advertises hybrid viewer key exchange, and API Gateway
REST domains report the PQ security policy; the probes above establish actual
negotiation only for the probing client. The three socket CloudFront origins
are configured HTTPS-only with `TLSv1.2` in origin SSL protocols. Their actual
managed connections and key groups were not captured, and AWS documentation
and API configuration should be rechecked together before changing them. AWS
owns both managed ends; reassess when AWS documents applicable hybrid origin
support or changes the origin configuration API. No independently actionable
Coupling implementation is established for that hop today.

MTCs require browser, CA and AWS/provider support, not a leaf-only change.
The maintainer should reassess when ACM, CloudFront and API Gateway announce
production MTC issuance and attachment support and supported clients can
validate it. There is no available deployment action established here, so no
separate implementation card is justified now.

## Closeout review

- **Question → evidence:** repository configuration and deployed page identify
  callers and hosts; read-only AWS mappings, certificate attachments and DNS
  connect them to their termination owners.
- **Measurement → finding:** SNI handshakes and root-store listings identify
  affected Amazon and GTS CA keys, with RSA alternatives and Auth0's sampled
  paths recorded separately. Actual Chrome path selection remains unobserved.
- **Decision → follow-up:** CPL-119 owns AWS issuance, rollout, renewal and
  rollback; CPL-120 owns provider continuity and browser checks. Each has a
  January decision point and a February target ahead of the cutoff.
- **Whole-change review:** reviewed the assessment and linked cards as one
  investigation, including cross-signs, client selection, shared consumers,
  provider ownership and explicit evidence limits. No production or test code
  changed. Chrome UI access and provider guarantees remain gaps assigned above.

## Execution log

- 2026-12-04. Chrome’s announcement makes CA-path verification the priority.
  CPL-77’s leaf-key and hybrid negotiation observations provide a starting
  inventory for the other recommendations.
- 2026-12-11. Live probes found affected AWS and third-party issuer paths;
  opened CPL-119 for AWS trust migration and CPL-120 for browser dependencies.
  The assessment remains open for provider continuity and remaining path evidence.
- 2026-12-11. Reconciled DNS and stage mappings, sampled RSA-only alternatives,
  documented issuer and renewal options, and assigned remaining browser and
  provider confirmation to the delivery cards. The assessment is complete with
  those evidence limits; remediation remains open.
