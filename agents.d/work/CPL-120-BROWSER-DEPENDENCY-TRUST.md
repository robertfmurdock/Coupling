# CPL-120 — Preserve browser dependency trust through CA migration

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-11; low confidence):** 4 hours. Assumes providers
publish migration evidence and replacement dependencies are unnecessary;
provider response or a replacement can add substantial time.

## Goal and constraints

Maintain Coupling's browser loading and sign-in as providers migrate away from
P-256 CA keys. [CPL-82](../work_completed/CPL-82-CHROME_HTTPS_TRUST_READINESS.md) observed
affected CA paths on `esm.sh`, `cdnjs.cloudflare.com`, `fonts.googleapis.com`,
`fonts.gstatic.com`, `kit.fontawesome.com` and `www.googletagmanager.com`.
The providers own issuance; the Coupling maintainer owns dependency selection.
The `esm.sh` imports are essential to application startup. Preserve existing
behavior and security policy when choosing any replacement.

## Feature flow

Browser → Coupling HTML → third-party modules, fonts, styles and scripts →
provider TLS termination. A trusted path is needed before the browser can
load each resource. Auth0 handles sign-in separately and should be rechecked
as its certificates renew.

## Acceptance evidence

- Before February 15, 2027, verify each retained browser dependency's actual
  served and browser-built CA paths, including relevant client alternatives,
  have no P-256 CA key and have a credible provider renewal disposition.
  Recheck Auth0 and any additional hosts discovered in normal browser flows.
- Exercise ordinary browser startup and sign-in with retained resources; if a
  critical provider cannot establish continuity, switch to a viable supported
  source with rollout and rollback evidence. Preserve module versions and
  functional and security contracts. A currently successful handshake is not
  evidence of the future policy outcome.

## Plan

1. Immediately check provider announcements and revocation timing, then by
   January 15, 2027, recheck each path; identify
   certificate owner, renewal timing and whether the provider will replace all
   affected chains. Cloudflare describes an automatic migration for managed
   certificates, but does not establish the configuration of each dependency.
2. Resolve material gaps with provider confirmation or a tested replacement,
   then verify browser startup and sign-in ahead of the target.

## Execution log

- 2026-12-11. Opened from CPL-82. [Cloudflare's migration notice](https://blog.cloudflare.com/pq-your-domain/)
  describes managed certificate replacement and an earlier Windows deadline;
  verify individual hosts rather than assuming that notice covers them.
