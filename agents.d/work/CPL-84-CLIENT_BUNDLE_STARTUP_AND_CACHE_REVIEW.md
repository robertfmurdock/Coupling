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
2. **Compare candidate families.** Rank representative module groups using the
   candidate comparison below. Record the expected user-facing improvement and
   the tradeoff that could outweigh it before choosing an experiment.
3. **Test against the control.** Fill in the scorecard for the chosen candidate.
   Use the measured result to justify a small implementation or retain the
   current delivery policy with the observed limits.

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
- Initial local production baseline at `114ac99a1`: the entry is 1,707,569
  artifact bytes, with 100 emitted JavaScript files totaling 2,619,188 bytes.
  Generated HTML has 21 import-map entries and no modulepreload links. Vite
  moves the template's 21 eager namespace imports into the entry, so the
  absence of inline module code in built HTML does not indicate deferral.
- Three unthrottled cold-profile/warm-refresh pairs in Chrome 158.0.8127.107
  put Welcome page-clock readiness at 697–822 ms cold and 231–264 ms warm.
  The BiDi modules category recorded 506 responses and about 1.22 MB of
  reported bytes in each cold sample. Each warm sample recorded 506 cached
  module responses. Two warm samples reported zero module bytes, while the
  first reported 544 module responses and 20,130 module bytes, with 56
  aborted requests across the sample. The retained CPL-54 run recorded 323
  module responses per sample on an earlier revision and browser patch. The
  count difference warrants a request-level comparison before attributing it
  to a dependency or bundler change. These totals cover the capture window
  through two seconds after readiness.
- The public `1.1.960` and `1.1.961` indexes have the same 22 CDN import
  URLs, and CPL-80 is the only commit between those tags. Its lockfile moves
  Vite from 8.2.1 to 8.4.1 and Rolldown from 1.2.3 to 1.3.4.
  The old entry's static local import graph contained 18 other files and
  totaled 1,464,787 artifact bytes including the entry. The new entry has
  no static local imports and is 1,703,560 bytes, up 238,773 bytes (16%)
  over that old graph, before dynamic startup imports on either release.
  All 344 sources added to the entry map were already in the old static
  chunk maps. Most were Kotlin stdlib, coroutines, or serialization.
  This confirms redistribution of startup code and an increase in the
  static graph's emitted bytes. No matched historical browser run or
  isolated Vite/Rolldown version comparison establishes the timing effect
  or attributes the increase to a single bundler option.
- Targeted inspection repeated two cold/warm pairs on the local production
  build. In all four navigations, 506 esm.sh requests and six local JavaScript
  requests completed by Welcome readiness. The six were the entry, Welcome
  page, AnimationFrame, DataLoadState, CouplingLink, and DemoButton
  (1,722,016 artifact bytes combined, including 14,447 outside the entry).
  The remaining 94 files accounted for 897,172 artifact bytes and were
  unrequested during these Welcome captures. Their first-use timing is
  unverified. The six local scripts reported 1,723,872 protocol bytes per
  cold navigation and zero on both refreshes, when Chrome marked all six
  cached. Chrome also marked all 506 CDN responses cached on both refreshes.
  The earlier warm anomaly did not recur. The React entry response advertised
  a one-year immutable cache policy and a nonzero Age on the cold navigation.
- The public `1.1.969` and `1.1.974` indexes have identical URLs for all 21
  CDN imports. The current local index has the same URLs. Among 98 distinct
  local JavaScript asset names referenced from each published entry, the same
  three appeared in both releases (`Dsl`, `d3-array`, and
  `floating-ui.react-dom`). Public reads confirmed their immutable headers.
  The entry and all five chunks corresponding to observed Welcome scripts
  changed URLs. For example, the two AnimationFrame chunks reference different
  entry and DataLoadState hashes and have different generated import aliases.
  The published entry returned a CloudFront hit, which establishes edge reuse
  for that read. The three stable local URLs and the stable CDN URLs can be
  reused across these releases if a prior visit fetched them and retained them
  in the browser cache. Cross-release browser hits were not measured.

- Initial Vite map screen found no npm package implementation sources in the
  six local JavaScript files observed during Welcome. Approximate generated
  byte attribution from the entry map puts Kotlin stdlib at 305 KB,
  coroutines at 189 KB, and serialization core and JSON at 224 KB combined.
  Ktor client core and Apollo are also substantial. These are Kotlin/JS
  build inputs. Moving them to the CDN would require separately emitted
  compatible modules, beyond adding a public npm package to the import map.
  The existing 2.1 KB `d3-array` and 19.3 KB `floating-ui.react-dom` chunks
  did not load during Welcome and kept their URLs across the sampled releases.
  They remain candidates for comparing delivery on the routes that use them.

## Candidate comparison

Use the current production layout as the control. Compare the families below
before selecting an implementation. For a representative module group, record
its import path, when it is first needed, its observed cold transfer where
available, and whether its URL survives a representative client edit.

| Candidate | Expected benefit | Tradeoff to measure |
| --- | --- | --- |
| Defer code needed after Welcome | Less transfer and execution before Welcome is usable | Delay on the first affected action, shared imports, and required side effects. CPL-62 owns route-only CDN deferral. |
| Extract a stable local dependency group | Fewer bytes downloaded after a client release | Extra cold requests and whether the group actually keeps its URL through an unrelated edit. |
| Reduce the static startup graph | Recover some of the 16% emitted-byte growth observed across CPL-80 | Changes in total startup transfer and readiness after accounting for any extra chunks. |
| Compare local and CDN delivery for one library | Externalize a large eligible bundled library for independent cache reuse, or bundle an existing CDN group to reduce cold requests | Measure full transitive bytes and requests, URL stability after an update, first use, and compatibility of shared dependency versions. Use the generated import map and emitted source maps to confirm the implementation moved. |

For later-route CDN candidates, compare against the existing stable local chunks.
The emitted graph points to Pair Report as a starting flow for `d3-array`, and
Demo and contribution popups as starting flows for Floating UI. Verify when the
browser actually fetches each group. Score the first visit to the relevant route
and the first usable report or popup, plus repeat and post-update reuse. Keep
Welcome as a guard against accidentally making either library eager.

### Experiment scorecard

Use matched builds and browser conditions. Record the control and candidate
values, their difference, the spread across samples, and any missing evidence.
For the update case, start with a profile warmed on the same prior release and
compare the first visit to each updated build.

| User experience | Record | Current evidence |
| --- | --- | --- |
| First visit | Time to usable Welcome, startup JavaScript bytes and requests | Six local scripts and 506 CDN module responses by readiness in both targeted cold samples. The three baseline cold samples reached readiness in 697–822 ms. |
| First visit after an update | Time to usable Welcome, JavaScript bytes transferred, and previously fetched URLs that hit cache | Across 1.1.969 and 1.1.974, all 21 CDN import URLs stayed stable. The entry and five Welcome chunk URLs changed. Browser reuse across the update remains unmeasured. |
| First use after Welcome | Time to the affected usable action and JavaScript fetched on demand | No authenticated first-use measurement here. Reuse CPL-62 evidence for its flows. |
| Same-release refresh | Time to usable Welcome and JavaScript transferred | All six local scripts and 506 CDN responses were cached on both targeted warm refreshes. The three baseline warm samples reached readiness in 231–264 ms. |

Advance a candidate when it improves a user outcome beyond the observed
variation and the tradeoffs in the other affected flows are understood.
Keep artifact size, request count, and URL stability as explanations for
the result. The current evidence supports a control and identifies costs
worth testing. A matched candidate comparison is still open.
