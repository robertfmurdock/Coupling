# CPL-52 — Enforce a compatible content security policy

**Work card protocol: 4**

## Time

Resumed 2026-12-26 at approximately 15:12 EST (local clock). Earlier work began in November. Its focused time is unknown.

**Revised remaining-work estimate (2026-12-08; low confidence): 3 days.** This
is a current estimate, not an initial estimate. Remaining work spans policy
design, multiple authenticated and public flows, browser verification and
enforcement. Compatibility failures or deployment observation can extend this;
the first trusted-script slice is estimated at 4 hours. CPL-74 took roughly five
days request to closeout, but is not a close CSP comparison. The earlier
remaining-work range is preserved in Git history.

See the [timing evidence](../research/work-card-timing-retrospective.md); the
available intervals are not calibrated forecasts.

## Goal and Ownership

Implement and safely enforce a Content Security Policy for the Coupling web
client. This card owns CSP policy construction, trusted-script authorization,
compatibility checks and enforcement. Preserve Auth0, Slack/Discord OAuth,
analytics, GraphQL, WebSockets, GraphiQL and supported browser behavior.

Use the same application path with ordinary configured origins.
CSP is baseline behavior, independent of the
existing prerelease flag; test the features enabled by both flag states. Follow
[environment conventions](../context/ARCHITECTURE_CANONICAL.md#build-and-deployment).

## Related Card Disposition

- This is the sole active CSP owner. The completed
  [CPL-51 review](../work_completed/CPL-51-WEB_BEST_PRACTICES_REVIEW_REMEDIATION.md)
  delivered the original local report-only starting point and transferred CSP
  hardening here; its completed work is not reopened.
- [CPL-62](../work_completed/CPL-62-AUTHENTICATED_PERFORMANCE_CALIBRATION.md)
  completed the authenticated performance review and kept the existing CDN
  loading. Reuse its import inventory where build conditions match.
- [CPL-54](../work_completed/CPL-54-WEB_PERFORMANCE_MEASUREMENT_FOLLOWUP.md) is
  completed performance evidence. [CPL-63](../work_completed/CPL-63-ROUTE_SCOPED_CDN_LOADING.md)
  remains completed as a redirect to CPL-62. Neither owns unfinished CSP work.
- Collector and observation-subsystem proposals are will-not-do work recorded
  below, not additional cards or future deliverables.

## Design and Constraints

- Construct document policy at `IndexRoute`, which serves the final HTML and
  injects runtime configuration. Derive application, asset and socket origins
  from existing configuration. Static-host headers do not establish document policy.
- Authorize explicitly trusted generated scripts using per-response nonces or
  hashes of immutable emitted bytes. Never stamp nonces onto every script found
  in rendered HTML. Verify import-map, configuration injection and cache behavior.
- Resolve third-party loader trust, GraphiQL iframe inheritance/bootstrap and
  Emotion styles from actual requirements. Preserve package versions, dependency
  parameters and shared React identity. Do not widen policy to hide unknowns.
- Use response headers for report-only discovery; a meta tag cannot supply a
  report-only policy. Discovery evidence is not enforcement or compatibility proof.
- Use existing server response tests and the normal application browser suite.
  Add tests alongside application behavior, not a separate CSP observation tool,
  synthetic instrument suite or reporting subsystem. Follow
  [tooling purpose and lifetime](../context/TOOLING_LIFETIME.md).
- No new report receiver, deployed collection service, AWS resources, gateway
  methods, roles, log groups or feature flags. Field telemetry is not a prerequisite.
  Do not restore the discarded manual-production-edit experiment workflow.
- Retain only sanitized findings: fixed dependency/directive categories and
  counts, never raw URLs, identifiers, queries, samples or console dumps. Record
  capture conditions, truncation, pending requests and uncovered flows.

## Acceptance Evidence

- Release HTML/import map and required transitive resources are understood;
  distinguish document navigation, subresources and application connections.
- Existing server tests verify delivered policy, trusted markup, nonce freshness
  or hash matching, configuration variations and HTML caching behavior.
- Normal application browser tests prove required scripts execute and deliberately
  unauthorized scripts are blocked through the actual document-rendering path
  with release assets. Report-only discovery must preserve required behavior.
- Exercise Welcome, authenticated party/contribution views, Auth0 return,
  Slack/Discord authorization navigation and return, GraphiQL query execution,
  WebSockets and incubating features. Record real-service/browser gaps explicitly.
- After an authorized release, verify delivered headers and real integration
  behavior through existing infrastructure. No environment promotion sequence.

## Feature Flow

A browser requests an application route. Express fetches the versioned Vite
document, replaces build-time nonce attributes, injects escaped runtime
configuration and serves uncached HTML with the matching report-only policy.
The browser loads the module graph through the import map. GraphiQL reads
the nonce from Vite metadata for its embedded document.

## Plan

1. Verify successful Slack and Discord installation returns with authorized
   test workspaces and check remaining supported browsers, especially Safari.
   Confirm regional analytics delivery. GraphiQL sandbox isolation remains
   a separate design decision.
2. Once compatibility gaps are resolved, switch IndexRoute to enforcement
   and update the packaged response contract in the same slice. Repeat the
   authorized and unmarked script checks below with release assets.
3. After an owner-authorized release, verify the delivered header, fresh
   nonces, no-store and real integrations through the existing infrastructure.
   Leave this card open until that evidence is available.

Each implementation slice follows [AGENTS.md](../../AGENTS.md), including focused
red–green–refactor and the full `./gradlew check` commit gate. No artificial red
is required for documentation. Pushing, release and deployment need authorization.

## Execution Log

### Application scripts · 2026-12-26

Vite marks release scripts, preloads and its nonce metadata before runtime
values enter the document. Express substitutes only the designated nonce
attributes and creates a separately authorized configuration script. This
trusts the release artifact, including the existing Font Awesome and Tag
Manager loaders and scripts they load under strict-dynamic. No CDN host
grant was added. Caddy no longer adds a competing application policy.

The packaged Express test covers flag-off responses, fresh nonces, no-store,
an unmarked script, configuration escaping and shared asset rewriting.
The local flag-on Welcome check used Chrome 159 with release assets.
All 21 import map entries matched generated CDN URLs and parameters.
Local HTTPS readback after proxy reload showed a single report-only policy.
This was a markup and response check without a network capture. Pending
requests, truncation and transitive coverage are unknown. No enforcement,
deployed verification or external OAuth return is claimed.

### GraphiQL · 2026-12-26

The signed-in editor returned a read-only query result before and after its
three pinned scripts and inline bootstrap received the parent nonce. The
temporary WDIO scenario used local release assets with prerelease enabled.
Playwright flagged the pre-existing sandbox combination of scripts and
same-origin access. The editor depends on direct parent fetcher access.
Keep the warning policy and sandbox intact. The retained client browser test
checks nonce propagation for all four scripts. Repeat query execution under
enforcement separately. Isolating the frame requires a separate decision
about replacing the parent fetcher bridge.

A fresh signed-out Chrome 159 local Welcome visit ended two seconds after
the entry control appeared. Release assets with prerelease enabled loaded
504 esm.sh scripts, 25 static scripts and both third-party loaders. The two
image responses were static assets. No failed, pending or HTTP error requests
were observed. Counts used live events without a truncation limit. This
cannot classify the older unknown image or prove authenticated coverage.

### Resource policy · 2026-12-26

The document policy uses the resolved asset origin for CSS, fonts and the
manifest. The socket follows the configured app scheme and socket authority,
including a non-default port. Same-origin connections cover GraphQL. Auth0
uses frames and requests. OAuth navigations do not need connection grants.
Inline styles remain for Emotion, style attributes and the editor. HTTPS
images accommodate user-provided avatars and redirects. Data images cover
inline assets. No worker is required by the observed Welcome flow.

A repeat with the expanded report-only header under the same local Welcome
conditions had no observed violations or pending requests. This does not
prove enforcement or cover regional analytics endpoints.

### Local enforcement experiment · 2026-12-26

The outgoing policy remains report-only in both flag states. The packaged
response test checks that no enforcing header accompanies it. Successful
provider returns, regional analytics and Safari remain unverified, so the
owner requested a smaller safe increment. Keep the cancellation scenarios.

During the local experiment a Playwright case loaded Welcome and tested an
inherited frame with one authorized control. The browser rejected both a
parser-inserted unmarked script and an inline handler. Chrome allowed a
script dynamically created by executing code under strict-dynamic. That
case cannot establish rejection of unauthorized parser-inserted scripts.

Local release assets in Chrome 159 covered Auth0, account, party, contribution
views and cancellation returns for both flag settings. The local setting was
restored. With prerelease enabled, a signed-in GraphiQL query succeeded and
the pair assignments view received a socket frame. Temporary checks used
the normal browser fixtures. Navigation from Incubating reached Discord
and Slack. A provider telemetry warning failed the Slack browser-log check.
Neither installation was approved. Browser runs also saw intermittent
GraphQL and socket failures in party tests. The subsequent suite passed.

Chrome 159 and Firefox 162 loaded Welcome and rejected unmarked script
in inherited markup. Fresh visits used the same two-second cutoff with
no pending requests or event cap. Firefox emitted two unclassified warnings.
No Safari, regional analytics or deployed enforcement claim is made.

## Existing Evidence and Limits

### Production and entry points · 2026-11-20

- Release generation at `60c09477d` produced a 22-entry import map matching the
  generated `cdn.json` and live document, including dependency/version parameters.
  Every entry used `esm.sh`; transitive requirements still need contextual review.
- The public document returned HTTP 200 through API Gateway/Express without CSP,
  report-only or reporting endpoint headers. Asset responses came through
  CloudFront/S3. Code inspection identified `IndexRoute` as document-header owner.
- One fresh Chrome visit observed 323 esm.sh script responses, 21 asset-host
  scripts, Font Awesome and Tag Manager loaders; CSS/fonts came from the asset
  host, cdnjs, Google Fonts and Font Awesome. Analytics reached Google Analytics.
  These are session observations, not a complete dependency allowlist.
- Login navigated to Auth0. Signed-out GraphiQL did not render within eight
  seconds. Neither observation proves authenticated-return or query compatibility.
- Prerelease exposed only the existing root/proxy API routes and no CSP headers.
  This historical check does not establish other deployments' current state.

### Signed-in sandbox · 2026-11-20

The session covered Auth0 sign-in/return, pair assignments, contributions and
opening GraphiQL. Aggregation was session-wide, so requests cannot always be
attributed to a view. Same-origin GraphQL returned four HTTP 200 responses, an
Auth0 fetch succeeded and a socket frame was received. GraphiQL requested unpkg
and jsDelivr scripts/styles, but query execution was not verified.

Images included the asset host, DiceBear, Robohash, Gravatar and WordPress image
redirect hosts. Fonts/telemetry included Google Fonts, Font Awesome and Google
Analytics. Other parties can use other avatar sources. Auth0's hosted document
has its own subresources; those navigations do not justify Coupling policy grants.
Slack/Discord OAuth return and the supported-browser matrix remain unverified.

### Welcome dependency discovery · 2026-11-22

The [normal-origin capture](../research/WEB_CSP_WELCOME_LOCAL_DISCOVERY.json)
used release assets at `https://localhost/welcome/`, Chrome 158.0.8127.36, measured
1280×700 viewport, prerelease features enabled and 22 import-map entries. It
checked the exact response-header candidate `default-src 'self'; base-uri 'none';
object-src 'none'; frame-ancestors 'self'`, without reporting endpoints or samples.
The window ended two seconds after the Welcome control appeared.

It recorded 792 report-only events with zero drops: three inline-script events,
646 esm.sh script events, 57 local-static script events, five inline-style events
and known font/icon/analytics requirements. These are events, not distinct
resources. There were 363 completed network responses (323 esm.sh), with no
recorded HTTP errors, failures or pending requests. One image category was
`other`; investigate before selecting an image grant.

This signed-out discovery pass does not establish enforcement, authenticated
compatibility, the prerelease-off configuration or GraphiQL/OAuth coverage. Its
one-off recorder and experimental header edits are not maintained source.
The [rejected proxy attempt](../research/WEB_CSP_WELCOME_PROXY_REJECTED.json) is
partial evidence only: changing the origin broke the static host's CORS contract.
BiDi response overriding also failed to prove browser policy replacement. No
CORS exceptions or browser-security bypasses were introduced.

## Disposition of Discarded Work

Earlier local work explored a collector, standalone server export and opt-in
header, then a browser observation subsystem with tool-only tests. All were
removed from outgoing source, tests, fixtures and build wiring. No collector was
deployed. The owner rejected the infrastructure expansion and ongoing maintenance
of exploratory tooling. This record preserves conclusions, not recipes to rebuild
those systems. The original local history is on
`backup/cpl52-before-outgoing-review-20261123`.

The prior documentation-only slice `bf54e769d` passed the full check after removal
of CSP tooling (697 tasks, 1m 19s), including normal application E2E. No CSP
implementation is currently delivered by that slice. This follow-up consolidates
the plan and shared tooling guidance. `fish -lc './gradlew check --no-daemon'`
passed outside the sandbox (697 tasks, 24s: 56 executed, 641 up-to-date).
Local document links and `git diff --check` also passed. This follow-up changes
only documentation; no source, tests, build logic or runtime behavior changed.

## Source Inventory

| Owner/source | Loading behavior | CSP work to resolve |
| --- | --- | --- |
| `client/build.gradle.kts` (`lookupCdnUrls`) and `scripts/cdn-lookup/.../CdnProvider.kt` | Generates `client/build/cdn/cdn.json` (passed to Vite as `VITE_CDN_JSON_PATH`), using versioned `https://esm.sh/` URLs and dependency/external query parameters. This is generated output, not a root-level checked-in file. | Capture the generated map for the release under review and its transitive module requests; package versions alone do not describe the complete request graph. |
| `client/vite/cdn.settings.json`, `client/vite/vite.config.mjs` | Selected dependencies are external to Rollup. Vite reads the generated map and injects imports/global assignments into HTML; serve mode substitutes development references. | Review production and serve outputs separately. Preserve React/shared dependency identity. The current local script allowlist omits `esm.sh`; enforcement cannot safely be copied from it. |
| `client/src/jsMain/resources/index.html` | Inline import map, inline module bridge, environment assignments, analytics initializer; external Font Awesome kit, Google Fonts CSS, versioned CodeMirror CSS, Google Tag Manager script. | Distinguish build-stable script hashes from response-specific config; inspect kit/font/analytics descendants. Existing SRI on CodeMirror does not authorize scripts under CSP. Mutable kit/analytics resources need an explicit strategy. |
| `server/.../express/route/IndexRoute.kt` | Fetches built HTML from `Config.clientUrl`, rewrites static asset URLs, injects a configuration script into head, and streams HTML. Config includes auth domain/client ID, basename, asset and socket hosts. | Per-response nonces, if selected, must coordinate the HTML response header and trusted script construction here. Do not blanket-authorize every script encountered during HTML rewriting. Static-host headers are not the application's document headers. |
| `client/.../graphql/GraphiQL.kt` | Sandboxed `srcDoc` iframe with scripts/same-origin allowed; React/ReactDOM 18.3.1 from unpkg, GraphiQL 3.8.3 JS/CSS from jsDelivr, inline bootstrap and style attributes. Versioned external resources have SRI. Fetcher is passed from the parent. | Test iframe policy inheritance and bootstrap explicitly. Noncing only the outer page is insufficient evidence that the embedded editor works. Retain introspection/query behavior without storing credentials or query content in reports. |
| Emotion-styled client/components | Runtime CSS generation is used throughout, including popup styling. | Inspect actual style elements and style attributes before removing `style-src 'unsafe-inline'`; script authorization does not resolve style authorization. |
| `Caddyfile`, mounted by `docker-compose.yml` | Caddy supplies the original local diagnostic report-only header. The static.localhost block also has a diagnostic header. Static host allows reads from localhost. Socket host proxies separately. | Local policy is observational, not enforced protection or proof of production header ownership. Capture headers at the deployed app and asset origins; establish production owner before editing rollout logic. |
