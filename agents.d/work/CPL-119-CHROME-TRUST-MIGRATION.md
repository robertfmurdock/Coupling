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
Supported Coupling clients may be required to upgrade their connectivity;
most are Chrome, and the distributed CLI can require a version update. Verify
the actual minimum versions and any independently operated callback clients
before selecting and deploying a certificate.
Use an AWS-supported, managed issuance and renewal path. Coupling will migrate
as quickly as practical when AWS provides it; separately managed certificate
issuance or renewal is outside this card's scope.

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

**Blocked:** AWS has not yet been shown to provide a supported, managed path
with a compliant CA chain and continuing renewal guarantee. Use public AWS
information to resolve the dependency; do not open a support case.

1. On resume, check recent AWS/ACM and Amazon Trust Services announcements and
   documentation for a supported migration, schedule, customer actions and
   renewal-chain guarantees. Reassess by January 15, 2027. Confirm access to the
   authoritative DNS account before relying on replacement validation.
2. Establish AWS's supported compatible issuance and renewal path and supported
   key types. Test issuance and attachment without relying on overlapping
   regional wildcard certificates. Roll out and verify as quickly as practical,
   with recovery time before target where AWS's schedule permits.

## Questions for public AWS information

For the four ACM public certificates in `us-east-1` for `*.zegreatrob.com`,
`*.coupling.zegreatrob.com`, `*.sandbox.coupling.zegreatrob.com`, and
`*.prerelease.coupling.zegreatrob.com`, the currently served chain includes
P-256 Amazon CA keys and the certificates expire April 15, 2027. They are
attached to regional API Gateway custom domains and CloudFront distributions.
Chrome plans to distrust P-256 CA keys on March 15, 2027.

1. Will AWS proactively reissue and deploy these existing certificates on
   paths without P-256 CA keys before that date? When, and will their ARNs and
   attachments remain unchanged? If not, what exact customer action is required?
2. For new and renewed ACM public certificates, which leaf key algorithms and
   issuing paths will ensure no P-256 CA key is in any client-built chain,
   including the trust anchor and alternate paths? What continuing guarantee
   applies to managed renewal, and when does it take effect?
3. Which compatible leaf algorithms are supported for these regional API
   Gateway custom domains and CloudFront distributions? How should we safely
   migrate and roll back when API Gateway warns that overlapping certificates
   can result in either certificate being served?
4. Can existing DNS validation records be reused for replacement requests,
   and are there service-specific propagation or renewal considerations for
   the shared wildcard attached to API Gateway, CloudFront and `www`?

Find applicable public AWS documentation or commitments and the expected
schedule. The maintainer does not plan to open an AWS Support case.

## Execution log

- 2026-12-11. Opened from CPL-82's live-chain assessment. ACM documents
  [random intermediate assignment](https://docs.aws.amazon.com/acm/latest/userguide/acm-certificate-characteristics.html)
  and [API Gateway warns about overlapping certificates](https://docs.aws.amazon.com/apigateway/latest/developerguide/apigateway-regional-api-custom-domain-create.html).
  ACM supports [managed public certificate key choices](https://aws.amazon.com/certificate-manager/faqs/)
  and [imported certificates](https://docs.aws.amazon.com/acm/latest/userguide/import-certificate-prerequisites.html),
  but neither fact guarantees a compliant renewed CA path. Provider confirmation
  and direct verification are needed before selecting the migration.
- 2026-12-11. Prepared the support questions; the maintainer chose not to send
  them in this session. ACM reports successful DNS validation and renewal for
  all four wildcards, and their four validation CNAMEs resolve to the values ACM
  reports. The zone delegates to `ns57.domaincontrol.com` and
  `ns58.domaincontrol.com`; this identifies nameservers, not the administrator
  or proof of write access. Confirm access before relying on replacement DNS.
  No issuance or attachment was changed. Provider guarantees remain open.
- 2026-12-11. Public review: AWS's [December 2 PQ statement](https://aws.amazon.com/blogs/security/accelerating-the-adoption-of-post-quantum-cryptography/)
  discusses AWS API endpoint migration and promises updated guidance; it does
  not commit to replacement of customer ACM certificates. The reviewed
  [ACM guidance](https://docs.aws.amazon.com/acm/latest/userguide/acm-certificate-characteristics.html)
  assigns intermediates randomly by certificate type and does not specify a
  Chrome migration or renewal-chain guarantee. No such public commitment was
  found in this search; this does not rule out private communications.
  [DNS renewal guidance](https://docs.aws.amazon.com/acm/latest/userguide/dns-renewal-validation.html)
  states 198-day certificates renew 45 days before expiry. The production
  wildcard's current September 29–April 15 validity is approximately 198 days,
  implying routine renewal around March 1, after our February 15 target and
  shortly before Chrome's cutoff; do not rely on it as a migration plan.
  An [independent December 6 experiment](https://dev.classmethod.jp/en/articles/acm-chrome-p256-ca-chain/)
  observed P-384 ACM chains on regional API Gateway and CloudFront, and found
  restricted clients unable to connect to a P-384-only ALB. This is evidence
  for a candidate, not an AWS guarantee or proof of Coupling client support.
  API Gateway's [documented 2048-bit public-key limit](https://docs.aws.amazon.com/apigateway/latest/developerguide/how-to-specify-certificate-for-custom-domain-name.html)
  remains ambiguous about algorithms; confirm it with AWS and test our policy.
- 2026-12-11. The maintainer accepts requiring Coupling clients to upgrade
  their connectivity, including a mandatory CLI version update. This makes
  P-384 a practical candidate without preserving every older client; establish
  supported versions and verify browser, CLI, SDK and callback connectivity
  before rollout. The issuer and renewal guarantees remain unresolved.
- 2026-12-11. The maintainer requires AWS-supported, managed certificate
  issuance and renewal. Coupling will migrate promptly when AWS provides a
  compatible path; operating a separate certificate renewal process is out of
  scope. AWS's availability and guarantees therefore remain a dependency.
- 2026-12-11. Paused migration pending evidence of an AWS-supported managed
  path and its renewal continuity. The maintainer chose public information as
  the source for AWS's response; no support case will be opened. Check public
  announcements and documentation on resume.
