# CPL-84 — Balance client bundles, caching and startup responsiveness

**Work card protocol: 2**

## Goal and constraints

Explain the entry-bundle growth around
[CPL-80](../work_completed/CPL-80-KFC_19_VITE_UPGRADE.md) and determine whether
the client’s bundle layout and external CDN delivery help Welcome startup and
repeat visits across releases. Recommend a disposition for each plausible
change, weighing startup transfer and readiness, later first-use cost, and
cache reuse. A measured recommendation is a complete outcome.

[CPL-62](../work/CPL-62-AUTHENTICATED_PERFORMANCE_CALIBRATION.md#route-scoped-cdn-loading)
owns authenticated route readiness and route-only CDN deferral. Reuse its
observations when available. Missing authenticated observations limit conclusions
about those flows and do not block the Welcome and cross-release cache review.

Preserve UI behavior, dynamic import behavior, release selection, and
[CPL-81’s write-once asset contract](CPL-81-SHARED_IMMUTABLE_CLIENT_ASSETS.md).
Use existing build and browser capabilities with read-only release access.
Apply the [tooling lifetime guidance](../context/GRADLE_PLAYBOOK.md#tooling-purpose-and-lifetime)
if a recurring analysis need emerges.

## Feature flow

```text
Kotlin/JS modules + external CDN imports
  -> kfc prepares the client npm project
  -> CDN lookup produces external module URLs and Vite externalization config
  -> Vite/Rolldown emits the entry, preloaded startup chunks including the
     separate Kotlin runtime group, and lazy chunks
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

## Outcome

The production build now groups the startup Kotlin stdlib, coroutines, and
serialization code in one content-hashed runtime chunk (`6af9a924d`). The
group retained its URL across both app-only edits. In the shaped simulated
update, the browser transferred 213,859 bytes of local JavaScript with the
split, down from 388,282 bytes. The matched browser comparison covered cold
Welcome and Demo first use. The separately collected normal Welcome runs do
not establish a cold-start speedup, and browser reuse across actual deployed
releases remains unmeasured.

Keep current CDN delivery. The tested alternatives either shifted cost into
first use or offered a small benefit with a less stable dependency boundary.
CPL-62 owns the authenticated route measurements and the decision on
route-only external dependency deferral.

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
- Read-only CDN screening compared the locked versions with the existing
  local chunks. Gzip values are per-response estimates from the retrieved
  bodies. React and React DOM are shared externals in the Floating UI
  variants.

  | Library | Stable local chunk | esm.sh default graph | esm.sh bundle graph |
  | --- | --- | --- | --- |
  | `d3-array@3.2.5` | 1 file, 980 gzip bytes | 2 files, 6,094 gzip bytes | 2 files, 6,107 gzip bytes |
  | `@floating-ui/react-dom@2.1.9` | 1 file, 7,551 gzip bytes | 9 files, 12,414 gzip bytes | 2 files, 9,880 gzip bytes |

  The standalone CDN graphs are larger, but the existing Welcome capture
  already includes the same `d3-array@3.2.5/es2022/d3-array.mjs` path.
  The CDN entry selected by the version range used by d3-scale re-exports
  that exact URL, which advertises immutable caching and allows cross-origin
  reads. Pair Report and Contributions both import the local d3 chunk.
  This makes reuse of the already loaded CDN module a distinct candidate
  from shipping a new wrapper or bundle. Test whether the later action
  avoids the local request without shifting work into Welcome. Check direct
  route entry too, where the CDN module may still be cold. Floating UI was
  absent from the observed Welcome CDN graph, so its candidate currently has
  a larger independent graph and no demonstrated preexisting fetch to reuse.
- A focused Chrome import probe confirmed both sides of the d3 tradeoff.
  After Welcome, importing the exact CDN module reused the document's module
  with zero additional requests. The local import made one request and
  reported 2,182 protocol bytes. With fresh profiles on the same-origin
  health endpoint, where no app modules are loaded, the local and CDN
  imports each made one request and reported 2,810 and 7,222 protocol bytes,
  respectively. Five operation checks matched across variants
  (`tickStep`, `quantileSorted`, `bisect`, `bisector`, and `InternMap`).
  These are single library-level observations. They do not measure usable
  report or popup readiness, and cold module isolation does not reproduce
  a normal direct route's request graph.
- The current CDN settings feed both Vite externals and eager namespace
  imports. Adding d3 to that list as-is would also add an eager namespace
  import. A route experiment must preserve the lazy local consumer boundary
  and reuse the exact CDN implementation URL. The measured upside is one
  small avoided request after Welcome and the isolated cold cost is higher.
  Read-only local requests for the Statistics and Contributions List route
  shells returned the same entry URL and 21-entry import map as Welcome.
  This supports reuse on direct entry under today's eager CDN graph.
  Signed-in request order, time to usable content, and whether reuse survives
  removal of the eager transitive importer remain open.

- An isolated Vite rebuild reproduced the control's published-shape local
  output, including the entry hash and all 100 JavaScript files. Two explicit
  Rolldown groups were compared against it using the same compiled inputs.
  The runtime group matches initially imported Kotlin stdlib, coroutines, and
  serialization core and JSON. Both groups disable recursive capture. Each
  build pair differs only in a Welcome button label in the copied Kotlin/JS
  input. Gzip sizes below are per-file estimates. The update column sums the
  new URLs in the edited Welcome graph, assuming the base graph was cached.

  | Build | Local Welcome scripts | Cold Welcome gzip | Update Welcome gzip | Total emitted JavaScript |
  | --- | ---: | ---: | ---: | ---: |
  | Control | 6 | 386,771 B | 386,784 B | 2,619,188 B |
  | Stdlib group | 22 | 376,579 B | 235,419 B | 2,377,781 B |
  | Runtime group | 19 | 367,023 B | 213,077 B | 2,329,582 B |

  An empty group list reproduced the control, so the redistribution required
  a module selection. The broader runtime group saved an estimated 174 KB
  after the edit and performed better than the stdlib group on all four
  artifact measures. It still added 13 local Welcome scripts versus the
  control. These figures cover the local graph only and do not establish a
  readiness gain.
- Chrome smoke comparison served the control and runtime builds on a scratch
  loopback origin with gzip and immutable local assets. Each variant had three
  fresh profiles. Each profile visited the base Welcome page, then the edited
  release on the same origin. Time is page-clock time to observing the visible
  button. Bytes are protocol counters for local JavaScript only.

  | Metric | Control | Runtime group |
  | --- | ---: | ---: |
  | Cold Welcome readiness | 654–1,059 ms | 670–906 ms |
  | Cold local JavaScript bytes | 388,273 | 371,776 |
  | Post-update Welcome readiness | 210–218 ms | 186–201 ms |
  | Post-update local JavaScript bytes | 388,286 | 213,829 |
  | Post-update local scripts from browser cache | 0 of 6 | 16 of 19 |

  The browser reproduced the large post-update transfer reduction for this
  edit. Cold timing ranges overlap. The small post-update timing difference
  comes from sequential, unthrottled lab runs and is directional evidence.
  Carry the runtime group forward for a representative release-change and
  later first-use comparison. The scratch server did not exercise the
  production request path or authenticated actions.
- A second edit changed only the compiled application entry. The runtime
  group again retained 16 of 19 Welcome scripts, compared with zero of six
  for the control. A separate attempt to reduce requests using experimental
  common-chunk inlining yielded 23 Welcome scripts and 396,097 estimated
  cold gzip bytes, both higher than the simpler runtime group. It saved
  another 15 KB on the copy-edit update but increased total emitted gzip
  size. Keep the simpler group for runtime testing.
- A scratch Vite build externalized d3 and another externalized Floating UI
  through explicit consumer imports. The emitted graph kept both imports
  out of Welcome. The d3 build removed its standalone local chunk and
  pointed Pair Report and Contributions directly to the reused CDN module.
  Signed-in rendering remains unverified. Floating UI used the smaller CDN
  bundle with React and React DOM kept external.
- Two Chrome profiles per variant repeated cold Welcome, update, and then
  direct Demo entry with the party configuration popup selected. Chrome
  network emulation used 80 ms latency, 5 Mbps down and 1 Mbps up.
  Readiness was the visible Welcome button or Demo popup heading. Protocol
  bytes below include local JavaScript and any Floating UI CDN responses.

  | Metric | Control | Runtime group | Floating UI on CDN |
  | --- | ---: | ---: | ---: |
  | Cold Welcome readiness | 4,411–4,428 ms | 4,344–4,358 ms | 4,383–4,436 ms |
  | Post-update Welcome readiness | 1,104–1,134 ms | 843–844 ms | 1,088–1,120 ms |
  | Post-update Welcome bytes | 388,282 | 213,859 | 388,293 |
  | Demo popup readiness after Welcome | 875–881 ms | 782–788 ms | 882–973 ms |
  | Demo popup bytes after Welcome | 94,504 | 95,811 | 101,389–101,390 |

  For the runtime group this repeats the update transfer benefit under
  shaping, with no observed cold or Demo delay in this small sample.
  The runtime and control used the same entry edit. The Floating UI build
  used the Welcome copy edit. Floating UI added two CDN responses on Demo
  and none on Welcome, but increased Demo transfer with no observed timing
  benefit. Keep the stable local Floating UI chunk.
- Two additional shaped Chrome runs per variant checked the emitted modules
  after Welcome. In the d3 control, loading the Pair Report module fetched
  two responses totaling 31,272 protocol bytes. The CDN build fetched one
  response totaling 30,073 bytes with no new d3 request. The module exposed
  the same number of exports. This validates reuse for the rebuilt graph
  and puts the measured saving at one request and roughly 1.2 KB. It does
  not establish rendering parity or justify making the consumer depend on
  that specific CDN implementation URL.
- Bundling `@js-joda/core` locally removed it from Welcome without adding
  startup chunks. Vite placed it in the later TimeZone chunk. Under the
  same shaping, two samples per variant put cold Welcome at 4,453–4,462 ms
  with CDN delivery and 4,326–4,343 ms with local delivery. Local delivery
  saved about 58 KB at Welcome. The emitted TimeZone module then transferred
  70,315 bytes and imported in 434–436 ms, versus 30,095 bytes and
  235–237 ms when the CDN dependency had already loaded. This is evidence
  of the first-use tradeoff at the module boundary. It does not establish
  the effect on a usable date-dependent feature. Keep this out of the
  runtime-split slice and share the candidate with CPL-62 for route evidence.
- The runtime group retained its application-only update benefit when
  combined with local js-joda delivery in a build-only comparison. A
  separate modification to bundled stdlib changed 18 of the runtime
  layout's 19 Welcome URLs. Splitting stdlib, coroutines and serialization
  into separate groups changed 20 of 21 URLs after the same edit and added
  two requests on cold Welcome without improving application-update bytes
  (about 213 KB estimated gzip in either layout). The other groups import
  stdlib, so splitting them did not contain that churn. The single group
  remains the simpler candidate for application-only updates.
- The normal production Vite build uses the single startup-only runtime
  group. Its 113 JavaScript files match the tested scratch build byte for
  byte. The normal Welcome route rewrites all 13 module preload URLs to
  emitted assets on the shared path. The runtime preload returned HTTP 200
  with the local cross-origin JavaScript headers. The entry-only comparison
  kept the runtime chunk's content and URL.
- The normal Express Welcome run reached readiness at 830–857 ms across
  three fresh profiles and 263–290 ms across their refreshes. Each cold
  sample recorded 506 CDN module responses, matching the earlier control
  count. The normal-run readiness samples were slower than the earlier
  control run, which was collected separately. The scratch build comparison
  provides the matched evidence for the tradeoff. The
  normal Express runner aggregates static assets and does not set the
  production immutable cache header, so use the matched browser update
  experiment for the measured JavaScript reuse claim.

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
| First visit after an update | Time to usable Welcome, JavaScript bytes transferred, and previously fetched URLs that hit cache | Runtime grouping retained 16 of 19 scripts in both controlled application edits. Across 1.1.969 and 1.1.974, all 21 CDN import URLs stayed stable while the entry and five Welcome chunk URLs changed. Actual cross-release browser reuse remains unmeasured. |
| First use after Welcome | Time to the affected usable action and JavaScript fetched on demand | The control and runtime builds rendered the Demo popup. Module-level checks cover d3 and TimeZone. Reuse CPL-62 evidence for signed-in flows. |
| Same-release refresh | Time to usable Welcome and JavaScript transferred | All six local scripts and 506 CDN responses were cached on both targeted warm refreshes. The three baseline warm samples reached readiness in 231–264 ms. |

Advance a candidate when it improves a user outcome beyond the observed
variation and the tradeoffs in the other affected flows are understood.
Use artifact size, request count, and URL stability to explain the result.

### Disposition

| Candidate | Decision |
| --- | --- |
| Startup Kotlin runtime group | Implemented through the normal build. The simulated update reduced local JavaScript transferred by about 174 KB, with no observed loss in cold Welcome or Demo readiness in the shaped runs. |
| Stdlib alone, separate runtime groups, or runtime with common-chunk inlining | Set aside. Each added more Welcome requests than the single runtime group. Separate groups did not contain hash churn from a stdlib edit. |
| Floating UI on CDN | Keep local. Demo transferred more bytes with CDN delivery while the local chunk already had release-stable URLs. |
| d3-array on CDN | Keep local for now. The rebuilt module saves one small request and introduces a direct CDN implementation URL. Signed-in rendering parity is unverified. |
| js-joda locally bundled or deferred | Keep the existing delivery for this slice. The local version moved 58 KB off Welcome and added 40 KB to first TimeZone import. Share the finding with CPL-62 for its route-level deferral decision. |
