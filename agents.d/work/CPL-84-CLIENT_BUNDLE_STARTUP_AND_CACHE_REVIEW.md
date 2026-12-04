# CPL-84 — Balance client bundles, caching and startup responsiveness

**Work card protocol: 2**

## Goal and constraints

Review and improve the production client asset layout so it balances transfer
size, effective caching across visits and releases, and a responsive startup.
Pay particular attention to returning users: assets they already fetched should
remain reusable when content is unchanged, while the app should reach its first
usable state without waiting on unnecessary code or request chains.

Do not optimize one bundle-size number in isolation. Report the entry bundle,
initially required assets, lazy assets, and total JavaScript separately. Where
possible, compare compressed transfer bytes and observed startup behavior as
well as stored object sizes. Keep unrelated UI and runtime behavior unchanged.
Do not add maintained analysis tooling unless recurring use is established.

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
  -> Vite/Rolldown creates the initial entry and lazy chunks
  -> content-hashed assets are published to the shared immutable prefix
  -> IndexRoute selects the release HTML and rewrites its asset root
  -> browser downloads, parses and executes the entry and requested chunks
  -> browser cache can reuse unchanged shared assets on repeat visits/releases
```

The review owns the path from production module graph through browser startup
and cache reuse. It does not change release selection or the write-once
publisher contract delivered in
[CPL-81](../work_completed/CPL-81-SHARED_IMMUTABLE_CLIENT_ASSETS.md).

## Acceptance evidence

- Establish a reproducible baseline for a cold first visit, a repeat visit with
  a warmed browser cache, and a visit after a release update. State the device,
  browser, cache state, route and readiness signal used; distinguish measured
  results from estimates.
- For the current release and a useful historical comparison, report entry,
  initial critical-path and lazy JavaScript bytes; total JavaScript bytes and
  asset counts; and compressed transfer bytes where observable. Show which
  assets are reused on repeat and cross-release visits.
- Trace the `1.1.960` to `1.1.961` entry-size change to bundler/configuration or
  dependency changes, and separate chunk redistribution from net application
  growth.
- Recommend a concrete chunking/cache strategy with its startup and repeat-user
  tradeoffs. If implementation is warranted, each change preserves correct
  dynamic imports, immutable asset URLs, and the current index-selection
  contract, and includes before/after measurements for the affected scenarios.
- Run the full required validation for any implementation slice. Do not require
  S3 writes from tests; use existing local or browser capabilities for measured
  startup evidence.

## Plan

1. **Measure and diagnose.** Compare production artifacts around the CPL-80
   upgrade and the current shared output. Map entry and lazy chunks to their
   modules, quantify bundler redistribution versus net byte growth, and capture
   cold, warm and cross-release startup/cache behavior using existing browser
   capabilities. Deliver a concise baseline and a recommendation before making
   production changes.
2. **Apply the smallest evidence-backed bundling change.** State the expected
   outcome and failure scenarios before tests, then adjust chunking or dependency
   inclusion only where measurements identify a real cost. Keep the slice
   independently useful and deployable; measure the same scenarios afterward.
3. **Review the whole result.** Confirm lazy navigation, repeat-visit reuse,
   startup readiness and release-to-release reuse still work. Record remaining
   tradeoffs, or close the card after the measured outcome is achieved.

## Execution Log

- Opened after CPL-81's first production release. The main entry bundle's size
  increase is much larger than the total JavaScript increase, suggesting
  redistribution across chunks. The cause and effect on actual cold and repeat
  startup remain to be measured.
