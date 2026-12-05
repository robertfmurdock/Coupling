# CPL-84 — Balance client bundles, caching and startup responsiveness

**Work card protocol: 2**

## Goal and constraints

Explain the entry-bundle growth around
[CPL-80](../work_completed/CPL-80-KFC_19_VITE_UPGRADE.md) and determine whether
the client’s bundle layout and external CDN delivery help Welcome startup and
repeat visits across releases. Recommend a disposition for each plausible
change, weighing startup transfer and readiness, later first-use cost, and
cache reuse. A measured recommendation is a complete outcome.

[CPL-62](CPL-62-AUTHENTICATED_PERFORMANCE_CALIBRATION.md#route-scoped-cdn-loading)
owns authenticated route readiness and route-only CDN deferral. Reuse its
observations when available. Missing authenticated observations limit conclusions
about those flows and do not block the Welcome and cross-release cache review.

Preserve UI behavior, dynamic import behavior, release selection, and
[CPL-81’s write-once asset contract](../work_completed/CPL-81-SHARED_IMMUTABLE_CLIENT_ASSETS.md).
Use existing build and browser capabilities with read-only release access.
Apply the [tooling lifetime guidance](../context/GRADLE_PLAYBOOK.md#tooling-purpose-and-lifetime)
if a recurring analysis need emerges.

## Feature flow

```text
Kotlin/JS modules + external CDN imports
  -> kfc prepares the client npm project
  -> CDN lookup produces external module URLs and Vite externalization config
  -> Vite/Rolldown creates the initial entry and lazy chunks
  -> content-hashed assets are published to the shared immutable prefix
  -> IndexRoute selects the release HTML and rewrites its asset root
  -> index import map and configured namespace imports make CDN modules
     available to the entry (currently imported eagerly)
  -> browser fetches startup dependencies and the entry's static imports
  -> route/action demand can load later local chunks and any externals
     that the startup path has not already requested
  -> browser and CDN caches may reuse unchanged content on repeat visits/releases
```

For this review, Welcome is usable when “Come on in!” is visible. Relate that
milestone to the startup request graph. Use the affected route’s usable action
as the milestone when evaluating later first use.

## Acceptance evidence

- **Delivery inventory.** Account for the entry, other startup-requested local
  chunks, later-loaded local chunks, external CDN modules, and total emitted
  JavaScript. Report sizes and counts for each applicable group. Trace static
  imports, preloads, eager CDN namespace imports, and dynamic imports to their
  consumers. Use the production graph and observed requests to establish which
  modules load before Welcome readiness and which first load on a relevant
  route or action. Label statically inferred consumers and unobserved flows.
- **Historical attribution.** Compare the `1.1.960` and `1.1.961` artifacts,
  source maps, and CPL-80 build changes to distinguish redistribution from net
  growth. If historical artifacts are unavailable, use the retained measurements
  and source diff and record which causes remain unverified. A historical timing
  comparison requires comparable measurements.
- **Welcome observations.** Run
  [`:e2e:measureWelcomePerformance`](../../e2e/performance/README.md) for matched
  cold profiles and warm refreshes. Record revision, browser, viewport, cache
  conditions, readiness, and sample variation. Its aggregate BiDi report
  includes requests through two seconds after readiness and omits request URLs
  and headers. Use targeted browser Network inspection for individual request
  timing and cache observations. Keep only relevant public asset paths and
  measurements. Label artifact bytes, compressed estimates, and observed
  browser-protocol bytes separately.
- **Cache reuse.** For representative external modules and local hashed chunks,
  compare exact URLs or versions and available cache headers across releases.
  Record which assets the earlier visit requested. Distinguish observed browser
  cache hits, conditional responses, CDN edge-cache observations, and reuse
  inferred from stable URLs and headers. Compare JavaScript URLs separately
  from HTML, which embeds the release version since
  [CPL-85](../work_completed/CPL-85-CLIENT_RELEASE_VERSION_VISIBILITY.md).
- **Decision and validation.** Record whether to retain or change delivery for
  each investigated module group, with the evidence and unresolved questions
  behind the decision. An implementation requires a concrete avoidable cost, a
  safe import boundary, and an affected flow that can be measured. Compare
  transfer, readiness and any affected later first use under matched conditions
  before and after the change. Follow the
  [repository slice protocol](../../AGENTS.md) for implementation and validation.

## Plan

1. **Establish the baseline.** Build `:client:jsBrowserProductionVite` and trace
   `lookupCdnUrls`, `client/vite/vite.config.mjs`, and the index template into
   the emitted HTML and imports. Start the historical comparison with the
   measurements below and use the
   [retained Welcome capture](../research/WEB_PERFORMANCE_CLOSEOUT_BASELINE.json)
   to establish the measurement context for the current run.
2. **Record the delivery decision.** Use the inventory, historical comparison,
   and browser observations to identify a specific avoidable cost or close with
   a recommendation and any evidence limits. Record the module group, affected
   flow, and expected observable improvement before proposing implementation.
3. **Deliver the smallest justified change, if any.** Validate the affected
   flows against the baseline and record the measured result and remaining
   tradeoffs.

## Execution Log

- The asset review after CPL-81 recorded the following historical evidence:

  - The entry bundle grew from 1,027,212 bytes in `1.1.960` to 1,703,560 bytes
    in `1.1.961`, then remained near 1.70 MB; `1.1.969` is 1,707,237 bytes.
  - Total `.js` assets grew from 2,363,839 bytes in `1.1.960` to 2,616,980 bytes
    in the new shared output, about 253 KB (11%), while the entry itself grew
    about 66% and the JavaScript asset count fell from 117 to 100.
  - The entry source map lists 344 more sources for `1.1.961` than `1.1.960`,
    primarily Kotlin standard library, serialization and coroutines modules. This
    points to a change in chunk distribution. The increase coincides with
    [CPL-80's kfc/Vite/Rolldown upgrade](../work_completed/CPL-80-KFC_19_VITE_UPGRADE.md);
    confirm the cause before attributing the change to a specific dependency or
    bundler behavior.
  - CPL-81 now serves content-hashed assets from a shared immutable path. The
    first live shared entry is about the same size as `1.1.968`, but its benefit
    to returning users depends on which chunks they previously fetched and on
    their cache state.

  These figures describe S3 artifacts. Compressed transfer and startup impact
  remain to be measured.
