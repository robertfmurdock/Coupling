# CPL-119 — Preserve Chrome trust for Coupling's AWS endpoints

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-11; low confidence):** 1 day. Assumes compatible
issuance and existing DNS validation are available. Provider confirmation,
certificate issuance and DNS access may add waiting; overlapping API Gateway
wildcards and the shared certificate increase rollout uncertainty.

**Revised remaining-work estimate (2026-12-16; low confidence):** 1 day.
ACM plans automatic replacement. Allow time for compatibility and deployment
checks across the [CPL-82](../work_completed/CPL-82-CHROME_HTTPS_TRUST_READINESS.md)
inventory. Excludes the rollout wait and any recovery from client failures.

**Started:** 2026-12-11 approximately 15:33 -0500.

**Resumed:** 2026-12-16 approximately 10:49 -0500 after waiting for AWS.

**Completed:** 2026-12-16 approximately 13:40 -0500 on local master.
**Elapsed:** about 4 days 22 hours including the AWS wait, owner handoffs
and deployment propagation. **Focused:** roughly 1–1½ hours across both
sessions. Existing DNS validation and client compatibility kept the work
below the one-day estimate.

## Goal and constraints

Before February 15, 2027, preserve browser trust ahead of Chrome's announced
March 15 policy, allowing a month for recovery. [CPL-82](../work_completed/CPL-82-CHROME_HTTPS_TRUST_READINESS.md)
found that all seven Coupling-owned viewer names originally chained through
P-256 Amazon CA keys. The Coupling maintainer owns the AWS attachments and DNS;
AWS owns ACM issuance and renewal. Preserve navigation, assets, REST, SDK,
CLI, OAuth and webhook callbacks, and WebSocket live updates.
Coupling can require client upgrades, including a new CLI version. Check
supported runtimes and independently operated callbacks before rollout.
Keep issuance and renewal with ACM. The maintainer reviews and runs all
cloud changes in CloudShell. Codex supplies paste-ready commands in chat
one step at a time and performs read-only AWS verification.

## Feature flow

Browser and API callers → three REST custom domains → regional API Gateway.
Browser → three socket names and shared asset name → CloudFront. The three
regional socket custom domains also reference the socket certificates.
Preserve API and socket routing. The production REST and asset
names share `*.zegreatrob.com`, also attached to `www.zegreatrob.com`.

The sandbox socket viewer migrated independently. Its CloudFront
distribution uses the default execute-api origin. The regional custom domain
has a separate certificate attachment.

ACM issues four DNS-validated wildcard replacements in us-east-1 → API Gateway and
CloudFront serve the replacements → clients validate the P-384 subordinate
and Amazon Root CA 4. Compare actual attachments and client-built paths
before and after reissue. AWS controls rollout timing.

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

## Outcome and closeout review

The maintainer applied four certificate replacements in CloudShell. ACM owns
issuance and renewal. API Gateway and CloudFront own TLS termination. All
seven viewer names and the shared website served P-384 chains through Amazon
Root CA 4 in the final checks. The manual switches supersede the February
reissue plan. Keep the four previous certificates for temporary recovery.
Before reverting, check the actual leaf and trust path behind the old ARN
and account for all shared consumers.

The existing [deployed smoke fixture](../../e2e/src/jsSandboxSmoke/kotlin/com/zegreatrob/coupling/e2e/test/SandboxWebSocketSmoke.kt#L45)
exercised the authenticated GraphQL and WebSocket boundaries in each stage.
A disposable party joined from two sessions showed presence and an assignment
broadcast, reconnected and was removed with an absence check. Browser and
CLI checks covered the other paths below. Callback URLs and routing stayed
intact. No interactive OAuth flow or signed Slack delivery was replayed.

The repository changes clarify cloud access and normal application testing.
Review found no application, stack or permanent test changes needed. Temporary
probes and fixture retargeting stayed out of the repository. The
[endpoint infrastructure review](../work/CPL-124-PUBLIC_ENDPOINT_INFRASTRUCTURE.md)
owns the residual association check and potential route simplification.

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
- 2026-12-16. Resumed after the [AWS Health event](https://health.aws.amazon.com/health/home#/account/event-log?eventID=arn:aws:health:us-east-1::event/ACM/AWS_ACM_PLANNED_LIFECYCLE_EVENT/AWS_ACM_PLANNED_LIFECYCLE_EVENT_f246226033da336261785376809b33950b87e5ec9a97f1ea4ac87ac2609aa7c3&eventTab=details)
  resolved the December 11 issuance question. New managed P-256 requests
  switch to P-384 January 6, 2027. Existing certificates start transitioning
  February 3 if IAM permits. AWS specifies a P-384 subordinate and Root CA 4.
  The notification copy ends early and gives no completion date. Keep the
  February 15 target ahead of the reported February 23 Windows change and
  March 15 browser cutoff. Verify deployment and renewal continuity separately.
- 2026-12-16. Read-only baseline in us-east-1. All four Amazon-issued P-256
  wildcards are in use, eligible for renewal and expire April 15, 2027.
  Last renewals succeeded and all four public CNAMEs matched ACM. No ACM
  key restrictions surfaced in customer-managed default policy versions or
  inline user, group and role policies. No service control policies were
  attached to the account or its root. This does not prove future issuance.
- 2026-12-16. API Gateway and CloudFront match the CPL-82 viewer inventory.
  ACM certificate ID prefixes under zegreatrob.com are `9b8d28a5` (apex
  wildcard), `26937bfc` (coupling), `8a33bf93` (sandbox.coupling) and
  `fa80657f` (prerelease.coupling). Regional REST domains use
  `SecurityPolicy_TLS13_1_2_PFS_PQ_2025_09`. Regional socket domains
  use `TLS_1_2` and the same certificates as their CloudFront viewers.
  [CloudFront supports P-384](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/cnames-and-https-requirements.html).
- 2026-12-16. Using each hostname as SNI, Chrome 159.0.8154.59 reported
  a P-256 leaf → Amazon ECDSA 256 M04 → Amazon Root CA 3 on all eight
  names. Node 24.16.0 also showed a Starfield G2 path through Root CA 3.
  Socket checks used HTTPS fetch, so live updates remain unverified.
  Chrome, Node and Corretto 25.0.5 accepted the [Amazon test host](https://valid.rootca4.demo.amazontrust.com/)
  with P-384 leaf → Amazon ECDSA 384 M01 → Amazon Root CA 4. No Kotlin
  certificate pinning found. These probes cover runtime TLS, leaving
  application behavior and other client versions open. The [CLI requires
  Java 25](../../cli/README.md#jvm-runtime). Slack manifests target the REST
  command route; the provider's outbound TLS path remains unobserved.
- 2026-12-16. The maintainer chose early managed issuance to test the
  sandbox socket ahead of automatic replacement. The configured read-only
  role cannot request certificates. AWS denied the request without issuing
  one. This limits manual provisioning and does not establish a restriction
  on ACM reissue. All cloud writes belong to the maintainer in CloudShell.
  The sandbox distribution serves only the sandbox socket alias with
  SNI and `TLSv1.2_2021`. Before migration, the authenticated smoke delivered
  a live update and verified disposable party cleanup on the P-256 path.
- 2026-12-16. The maintainer issued `2d9cefab-4594-497b-af18-f2cfc219b962`
  for `*.sandbox.coupling.zegreatrob.com` using existing DNS validation and
  switched CloudFront `E155H72X8X1574`. Deployed with only certificate fields
  changed. ACM reports renewal eligibility. Chrome 159 built a P-384 path
  through Amazon ECDSA 384 S28 to Amazon Root CA 4. Node 24 also showed
  the Starfield G2 cross-sign. OpenSSL matched the ACM leaf fingerprint
  over TLS 1.2 and 1.3 with socket hostname verification. Direct socket SNI
  to `d-dhx7ggoimc.execute-api.us-east-1.amazonaws.com` still served P-256.
- 2026-12-16. Ordinary use of the deployed app with user credentials is
  permitted. A fresh `./gradlew :e2e:sandboxWebSocketSmoke --rerun` verified
  authenticated readback, presence, broadcast, disconnect, reconnect and
  cleanup through the new viewer. Without `--rerun` Gradle skipped the task.
- 2026-12-16. The maintainer switched the regional sandbox socket to
  `2d9cefab`. API Gateway reported `AVAILABLE` with the new ARN about five
  minutes before direct socket SNI probes switched from P-256 to P-384.
  By 11:18 -0500 all three sampled regional addresses served the same leaf
  as CloudFront on TLS 1.2 and 1.3, through S28 to Root CA 4. The sandbox
  mapping to `0utgt7xzyi` and TLS policy stayed intact. ACM showed no
  remaining attachments for `8a33bf93`, retained for rollback. Authenticated
  live updates through CloudFront worked during and after propagation.
- 2026-12-16. The maintainer switched prerelease socket distribution
  `EKLH7265XI24V` and its regional domain to `82b60dc5`. Only the viewer
  certificate changed in the distribution. Chrome and Node saw P-384 S26
  through Root CA 4. ACM reported renewal eligibility. The disposable-party
  fixture temporarily targeted prerelease with its own audience and verified
  presence, broadcast, reconnect and cleanup via CloudFront.
- 2026-12-16. Regional mapping `94p9zs` still targets API `6rsh3iowef`,
  stage `prerelease`, with TLS policy `TLS_1_2` on the domain. Direct socket
  SNI to `d-1chrgfmxk7.execute-api.us-east-1.amazonaws.com` returned mixed
  certificates around 11:35 -0500. By 11:36 sampled TLS 1.2 and 1.3 paths
  matched the new viewer leaf. ACM still listed three AWS load balancers
  on `fa80657f` at that point. Keep the old certificate for rollback.
- 2026-12-16. The maintainer issued `75becb5e-6854-49f9-9fc8-1efd0c47fa55`
  for `*.coupling.zegreatrob.com`. OpenSSL verified sandbox and prerelease
  REST and the production socket names against the new leaf. Sandbox REST
  switched from `26937bfc` in about ten minutes. Mapping `4vz4c457ji` to
  sandbox and `SecurityPolicy_TLS13_1_2_PFS_PQ_2025_09` remained unchanged.
  ACM reported renewal eligibility. Five sampled addresses matched the leaf
  on TLS 1.2 and 1.3. Chrome 159 loaded Coupling Sandbox over TLS 1.3 with
  `X25519MLKEM768` and built the P-384 path through S29 to Root CA 4.
  Authenticated GraphQL, presence, broadcast, reconnect and cleanup worked.
  Chrome still observed P-256 M04 on prerelease REST.
- 2026-12-16. Prerelease REST switched to `75becb5e` in about 11 minutes.
  Direct probes briefly returned both leaves before TLS 1.2 and 1.3 matched
  the new fingerprint. Mapping to `himnv4xhq6` stage `prerelease` and the
  hybrid TLS policy stayed intact. Chrome 159 loaded both REST sites using
  TLS 1.3, `X25519MLKEM768` and P-384 S29 through Root CA 4. The disposable
  fixture temporarily targeted prerelease and verified authenticated GraphQL,
  presence, broadcast, reconnect and cleanup. ACM reported renewal eligibility
  with both REST domains attached. Production socket still served M04.
- 2026-12-16. Production socket CloudFront distribution `E2FH0YT088QSVC`
  deployed `75becb5e` with no other configuration changes. Chrome 159 built
  the P-384 S29 path to Root CA 4. OpenSSL matched the ACM fingerprint
  over TLS 1.2 and 1.3 and negotiated `X25519MLKEM768` on 1.3. The disposable
  fixture temporarily targeted production and verified authenticated presence,
  pair broadcast, reconnect and cleanup through CloudFront. The separate
  regional custom domain still served M04 through Root CA 3.
- 2026-12-16. The regional production socket switched to `75becb5e` with
  policy `TLS_1_2` and mapping `ftg02i` to `lv62oozfvf` stage `prod` intact.
  Direct socket SNI against `d-fgetvwq4p1.execute-api.us-east-1.amazonaws.com`
  briefly returned mixed leaves. By 12:20 -0500 TLS 1.2 and 1.3 matched the
  public viewer's P-384 S29 leaf across nine sampled addresses. Direct TLS
  1.3 retained X25519 and CloudFront retained X25519MLKEM768. ACM showed
  no attachments on `26937bfc` and renewal eligibility for `75becb5e`.
  The separate old prerelease wildcard `fa80657f` still listed three AWS
  load balancers. The parent wildcard validation CNAME matched ACM.
- 2026-12-16. The maintainer issued `0a3dbf96-72f5-4c59-8f36-2cea92ac7176`
  for `*.zegreatrob.com` and switched production REST. OpenSSL verified the
  P-384 S22 chain to Root CA 4 for production REST, assets and `www`.
  Handshakes briefly mixed M04 and S22 after API Gateway became available.
  By 12:36 -0500 the five sampled addresses served S22 on TLS 1.2 and 1.3.
  Mapping to `lgo7x7sx96` stage `prod` and TLS policy stayed intact. Chrome
  negotiated TLS 1.3 with X25519MLKEM768 and Java 25 accepted the new chain.
  The disposable production fixture verified authenticated GraphQL, presence,
  broadcast, reconnect and cleanup. Both CLI redirects delivered 1.1.1054
  archives. Chrome still saw M04 on assets over QUIC.
- 2026-12-16. Assets distribution `E3B4H38HNI9I4H` deployed `0a3dbf96`
  with only the viewer certificate changed. Chrome 159 rendered all three
  welcome pages with successful shared asset responses, the P-384 S22 chain
  to Root CA 4 and X25519MLKEM768 over QUIC or TLS 1.3. Java 25 accepted
  the chain. Both CLI redirects delivered the same SHA-256 hashes for the
  JVM and JS 1.1.1054 archives as before the switch.
- 2026-12-16. ACM lists `www` as the only remaining attachment on the old
  parent wildcard. Its homepage returned HTTP 200 with M04. The separate
  old prerelease socket certificate still lists three AWS load balancers,
  though all sampled regional TLS 1.2 and 1.3 connections returned S26.

- 2026-12-16. CloudFront reported Deployed for `www.zegreatrob.com`
  (`E2BEN9GHMW51PO`, `0a3dbf96`). Configuration outside the viewer certificate
  matched the baseline. The homepage returned HTTP 200 and 29,045 bytes.
  OpenSSL matched the ACM leaf. Chrome 159 loaded RoB Murdock over QUIC
  with X25519MLKEM768 and built the P-384 S22 path to Root CA 4.
  JVM and JS CLI production party lists with a synthetic invalid token
  reached the expected HTTP 401, confirming transport and routing only.
- 2026-12-16. Listing all ACM key types across 17 enabled regions found ten
  Amazon-issued certificates, all in us-east-1. IAM had no server certificates.
  Dashboard and public-assets served RSA-2048 M01 and M04 respectively
  through Root CA 1. The default CloudFront certificate also used RSA.
  Of four P-256 predecessors, only `fa80657f` retained associations.
  Neither API Gateway domain inventory nor any of seven CloudFront
  distributions referenced it. All 18 regional prerelease socket probes
  across nine addresses on TLS 1.2 and 1.3 returned S26.
- 2026-12-16. All four P-384 and both RSA certificates were renewal eligible
  with matching public validation CNAMEs. Keep these records in place for
  [DNS renewal](https://docs.aws.amazon.com/acm/latest/userguide/dns-renewal-validation.html).
  The Health notice specifies the new P-384 issuer path and January 6 end
  of new P-256 issuance. The replacements expire July 2, 2027. Expect
  [managed renewal](https://docs.aws.amazon.com/acm/latest/userguide/acm-renewal.html)
  on the same ARNs under the new issuance policy. Verify the actual paths
  again after renewal since future certificates have yet to be issued.
