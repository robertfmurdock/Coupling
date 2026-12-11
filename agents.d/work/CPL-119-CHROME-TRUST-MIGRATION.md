# CPL-119 — Preserve Chrome trust for Coupling's AWS endpoints

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-11; low confidence):** 1 day. Assumes compatible
issuance and existing DNS validation are available. Provider confirmation,
certificate issuance and DNS access may add waiting; overlapping API Gateway
wildcards and the shared certificate increase rollout uncertainty.

**Started:** 2026-12-11 approximately 15:33 -0500.

## Goal and constraints

Before February 15, 2027, preserve browser trust ahead of Chrome's announced
March 15 policy, allowing a month for recovery. [CPL-82](../work_completed/CPL-82-CHROME_HTTPS_TRUST_READINESS.md)
found that all seven Coupling-owned viewer names currently chain through
P-256 Amazon CA keys. The Coupling maintainer owns the AWS attachments and DNS;
AWS owns ACM issuance and renewal. Preserve navigation, assets, REST, SDK,
CLI, OAuth and webhook callbacks, and WebSocket live updates.

## Feature flow

Browser and API callers → three REST custom domains → regional API Gateway;
browser → three socket names and shared asset name → CloudFront. Each viewer
must receive a certificate with a Chrome-trusted CA path and a sustainable
renewal, without changing API or socket routing. The production REST and asset
names share `*.zegreatrob.com`, also attached to `www.zegreatrob.com`.

## Acceptance evidence

- Each of `coupling.zegreatrob.com`, `sandbox.coupling.zegreatrob.com`,
  `prerelease.coupling.zegreatrob.com`, `socket.coupling.zegreatrob.com`,
  `socket.sandbox.coupling.zegreatrob.com`,
  `socket.prerelease.coupling.zegreatrob.com` and `assets.zegreatrob.com`
  serves a verified Chrome-trusted path with no P-256 CA public key, including
  the built trust anchor and relevant client-selected alternatives. Check the
  shared `www` attachment as well. Record SNI, chain, leaf and CA algorithms,
  and deployed attachment evidence.
- Verify the supported browser, SDK/CLI and live-update paths and preserve
  callback URLs. Record the renewal mechanism and evidence that renewed
  certificates will maintain a compliant chain; do not infer this from today's
  handshake or renewal eligibility alone.
- Plan rollback before changing attachments. A rollback to the old path is only
  a temporary recovery before the Chrome cutoff, not a compliant steady state.
  Account for shared consumers and AWS's warning that overlapping certificates
  on regional custom domains can result in either certificate being served.

## Plan

1. Immediately ask AWS/ACM what issuer migration and renewal guarantees apply
   to these existing wildcard certificates, when the change will be deployed,
   and whether reissuance or attachment changes are required. Reassess by
   January 15, 2027. Identify DNS administrator and validation records.
2. Compare a managed compatible issuance path and, if necessary, a separately
   managed imported certificate, including renewal and supported key types.
   Test issuance and attachment without relying on overlapping regional
   wildcard certificates. Roll out and verify with recovery time before target.

## Execution log

- 2026-12-11. Opened from CPL-82's live-chain assessment. ACM documents
  [random intermediate assignment](https://docs.aws.amazon.com/acm/latest/userguide/acm-certificate-characteristics.html)
  and [API Gateway warns about overlapping certificates](https://docs.aws.amazon.com/apigateway/latest/developerguide/apigateway-regional-api-custom-domain-create.html).
  ACM supports [managed public certificate key choices](https://aws.amazon.com/certificate-manager/faqs/)
  and [imported certificates](https://docs.aws.amazon.com/acm/latest/userguide/import-certificate-prerequisites.html),
  but neither fact guarantees a compliant renewed CA path. Provider confirmation
  and direct verification are needed before selecting the migration.
