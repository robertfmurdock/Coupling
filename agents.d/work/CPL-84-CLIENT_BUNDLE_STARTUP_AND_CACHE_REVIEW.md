# CPL-84 — Balance client bundles, caching and startup responsiveness

**Work card protocol: 2**

## Goal and constraints

Evaluate the client delivery hypothesis behind the CDN and lazy-loading design:
public dependencies that change at a different pace can be cached separately,
the initial Kotlin/JS payload can be smaller, and code used only in later areas
can be fetched when those areas are visited. Establish which code is actually
loaded before the first usable state and on later routes/actions, what can be
reused from browser or CDN caches, and whether the resulting transfer and
startup tradeoffs support that design. Explain the entry-bundle growth around
CPL-80 and recommend whether any delivery change is warranted. Implement a
change in this card only when the evidence identifies a concrete avoidable cost
and a safe independently useful boundary; a measured recommendation with no
code change is a valid completion.

Treat CDN externalization and page-level lazy loading as hypotheses, not goals
to maximize. A public dependency may still add startup requests, execution cost,
or first-use delay; determine whether its CDN delivery and cache policy offset
those costs. Classify a code group as later-area work only when the production
module/request graph shows it is absent before the relevant route or action and
is loaded when that route or action is used. Do not optimize one bundle-size
number in isolation: report entry, startup-requested local chunks, externally
hosted modules, later-loaded chunks and total JavaScript separately. Compare
compressed transfer bytes and observed startup/first-use behavior where the
existing evidence supports it, and distinguish measured values from artifact
size estimates. Keep unrelated UI and runtime behavior unchanged. Do not add
maintained analysis tooling unless recurring use is established.

[CPL-62](CPL-62-AUTHENTICATED_PERFORMANCE_CALIBRATION.md#route-scoped-cdn-loading)
owns investigation and implementation of route-only CDN dependency deferral.
This card may use its findings as evidence, but will not duplicate that change.
General client bundle layout, external dependency delivery, cross-release
asset reuse and the startup effect of the CPL-80 upgrade remain in scope here.

Initial evidence from the asset review after CPL-81:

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

These are S3 artifact measurements, not compressed network transfers or startup
measurements. Treat them as leads for the review, not as performance conclusions.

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
  -> route/action demand loads relevant local chunks and external modules
  -> browser and CDN caches may reuse unchanged content on repeat visits/releases
```

The review owns the path from the production module graph and CDN configuration
through browser startup, later route/action use and cache reuse. The first usable
state is the existing Welcome readiness signal (“Come on in!”) for the current
Welcome baseline; authenticated route readiness and route-only CDN deferral use
CPL-62's contracts and evidence. This card does not change release selection or
the write-once publisher contract delivered in
[CPL-81](../work_completed/CPL-81-SHARED_IMMUTABLE_CLIENT_ASSETS.md).

## Acceptance evidence

- Use the existing production build outputs and generated CDN configuration to
  account for the entry, startup-requested local chunks, external CDN modules,
  later-loaded chunks and total JavaScript for the current release and a useful
  historical comparison. Map groups to their module/route/action consumers;
  identify which are requested before Welcome readiness and which load on later
  use. Report artifact sizes and counts, and compressed bytes only where they
  are measured or clearly labeled estimates.
- Use the existing `:e2e:measureWelcomePerformance` baseline for matched cold
  profile and warm-refresh observations, including its recorded browser,
  viewport, readiness, network and limitations. Reuse CPL-62 evidence for
  authenticated routes and route-only CDN loading. Do not require a new browser
  runner, authenticated fixture system, production deployment or S3 write for
  this review.
- Assess repeat and cross-release reuse by relating observed requests/cache
  state where available to stable content-hashed URLs and the immutable cache
  contract established by CPL-81. Separate browser-cache reuse, CDN edge-cache
  reuse, conditional network transfers and inference; do not claim cross-release
  browser savings for assets a person has not previously fetched.
- Trace the `1.1.960` to `1.1.961` entry-size change to bundler/configuration or
  dependency changes, separating redistribution among chunks from net
  application growth. Explain whether CDN externalization changes the startup
  request/execution path and whether observed cache behavior supports its
  separate-delivery rationale.
- For representative externally hosted and local content-hashed dependencies,
  compare URL/version stability across releases and available cache headers or
  browser cache observations. This establishes whether a slower-changing
  dependency is independently reusable; a public CDN URL alone is not evidence
  of a browser cache hit or a startup benefit.
- Recommend a concrete disposition for the delivery hypothesis: retain,
  reconfigure, or reject each evidenced opportunity to externalize or defer a
  module group. Any page/area boundary must be supported by production import
  and request evidence, with startup readiness and later first-use behavior
  reported for affected flows. If implementation is warranted here, preserve
  dynamic imports, immutable asset URLs and index selection, and include matched
  before/after evidence for affected outcomes. Route-only CDN deferral remains
  with CPL-62.
- Run the full required validation for any implementation slice. Do not require
  S3 writes from tests; use existing local or browser capabilities for measured
  startup evidence.

## Plan

1. **Map and measure the delivery path.** Compare production artifacts around
   the CPL-80 upgrade and the current shared output. Map the entry, startup and
   lazy local chunks and external CDN modules to their consumers and request
   timing, including the index template's eager CDN namespace imports. Reuse the
   existing Welcome cold/warm baseline and applicable CPL-62 evidence. Quantify
   redistribution versus net growth and separate measured network/cache
   observations from artifact estimates.
2. **Decide whether a change is justified.** Compare initial readiness and
   transfer against later first-use cost and repeat/cross-release reuse. State
   which observed module group and boundary support any proposed split or
   externalization, and what evidence would show the change helped. If there is
   no concrete avoidable cost, record the recommendation and close without an
   implementation slice.
3. **Implement only an evidenced, in-scope change.** State the behavior,
   boundary, design, scenarios and expected failure before tests; then make the
   smallest independently useful client bundle/asset-layout change. Keep
   route-only CDN deferral in CPL-62. Measure affected outcomes against the
   baseline, review the whole result and record remaining tradeoffs.

## Execution Log

- Opened after CPL-81's first production release. The main entry bundle's size
  increase is much larger than the total JavaScript increase, suggesting
  redistribution across chunks. The cause and effect on actual cold and repeat
  startup remain to be measured.
- The review evaluates the delivery rationale directly: separate caching and
  loading for public dependencies, a smaller initial Kotlin/JS payload, and
  fetching area-specific code when first needed. CDN delivery and page/area
  boundaries remain hypotheses to assess against production imports, requests,
  cache behavior, readiness and first-use cost. CPL-62 retains ownership of
  route-only CDN dependency deferral.
