# CPL-93 — Verify shared client assets without a CLI process per asset

**Work card protocol: 3**

## Time

**Revised remaining-work estimate (2026-12-08; low confidence): 2 hours.** This
is a current estimate, not an initial estimate. The SDK-based implementation is
already recorded on the card; estimate covers remaining release timing,
asset-load and same-version retry evidence, review and any small follow-up.
Several releases, push/release authorization and access may add an unbounded
wait; a missed performance target could require more implementation. CPL-81’s
request-to-archive interval was about 1½ hours, excluding prior work. The
earlier remaining-work range is preserved in Git history.

See the [timing evidence](../research/work-card-timing-retrospective.md); the
available intervals are not calibrated forecasts.

Started approximately 2026-12-07 16:30 EST (opening commit); closeout
review completed approximately 2026-12-08 15:15 EST on local `master`. Elapsed
calendar time is approximately 23 hours, including an overnight pause and other
work. Focused time is roughly 2–4 hours (low confidence), based on the two
implementation slices, recorded measurements and the closeout session; commit
times and the log do not show all active work or waiting. The 2-hour estimate
above covered only the final remaining work, not the full card. The closeout was
pushed at approximately 15:15 EST on December 8, based on the push output.

## Goal and constraints

Reduce the release time of `:client:uploadToS3` while it keeps doing what
[CPL-81](../work_completed/CPL-81-SHARED_IMMUTABLE_CLIENT_ASSETS.md) made it
do. Before CPL-81 the task was a plain sync and took about 30 s. Since
`679bc13f0` it takes 3–6 min in every release, and it is now the largest
repeatable cost in the release step. The goal is to optimize the new work,
not to return to the old behavior.

Preserve the write-once contract:
- Shared assets are uploaded with `--no-overwrite`, `SHA256` checksums, and
  immutable cache metadata.
- Every asset is verified by checksum and `Cache-Control` before the index is
  published.
- Composite checksums fall back to a byte comparison.
- A differing object fails publication before the index is written.
- A repeated release with identical bytes succeeds.
- The versioned `index.html` uses `--if-none-match` and is never overwritten.

Keep the stub-AWS-CLI Testmints scenarios in
[`ClientPublicationTest`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTest.kt)
as the behavioral contract.

## Feature flow

```text
:client:jsBrowserProductionVite → dist/js/production/{index.html, assets/*}
  → :client:uploadToS3 (ClientPublicationTask)
      1. aws s3 cp --recursive --no-overwrite assets → coupling/shared/assets/
      2. for each asset (eight checks at a time):
           AWS SDK S3 HeadObject with checksum mode ENABLED
           compare SHA256 + Cache-Control
           (composite checksum → SDK GetObject + byte comparison)
      3. aws s3api put-object --if-none-match * → coupling/<version>/index.html
  → :deploy:<stage>:cloudFormationUpdate …
```

The task's owner is
[`ClientPublicationTask`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTask.kt).
This card ends at that task and does not change the release order.

## Starting evidence (2026-12-07)

- **Release timings** (from Gradle task start to the next task start):
  `6d37a63df` (pre-CPL-81) took 30 s and `679bc13f0` took 4 min. Since then
  releases have taken 3–6 min, for example 5 min 18 s in
  [run 47916699842](https://github.com/robertfmurdock/Coupling/actions/runs/47916699842).
  The CI log prints the task's output with a single timestamp, so the copy
  and verification phases cannot be split from existing logs.
- **Scale.** A production build has 294 asset files (35 MB, 4 over 1 MB).
  `coupling/shared/assets/` already has over 1,000 objects, so any listing
  needs pagination.
- **Per-call cost.** One `aws s3api head-object` takes about 0.7 s locally,
  or 1.1 s cold. Most of that is CLI start-up and credential resolution, not
  S3 latency. 294 sequential calls come to about 3.5–5 min, which matches the
  regression. This is an inference until slice 1 measures it.
- The recursive copy also checks each object against `--no-overwrite`
  internally, but it runs in one process with concurrency.

## Acceptance evidence

- A release log shows the time spent copying and the time spent verifying.
- `:client:uploadToS3` time drops meaningfully. The target is under 1 min
  for a release where most assets already exist, compared over several
  releases.
- All existing `ClientPublicationTest` scenarios still pass: retry without
  download, composite checksum by bytes, asset conflict stopping before the
  index, and index conflict preservation. Any new verification path has its
  own scenario, including a mismatch that must still fail.
- Successful releases and the TestKit retry scenario establish publication and
  retry behavior; a direct production retry is not required. The live entry
  JavaScript was retrieved successfully, without a browser execution check.

## Outcome and closeout review

The SDK verifies shared assets concurrently before conditional index publication.
Three subsequent releases took 4–7 s for copying and verification combined,
meeting the under-one-minute goal. An identical retry is covered at the task
boundary; a real same-version retry was not performed. The maintainer accepted
existing delivery and test evidence as proportionate to the objective.

### Component map and test walkthrough

`release` → `:client:uploadToS3` → shared asset copy → SDK verification →
conditional versioned index → deployed site.

- The existing [client release wiring](../../client/build.gradle.kts) supplies
  the production distribution to [ClientPublicationTask](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTask.kt).
  CPL-93 added phase timings and bounded parallel verification, first through
  the CLI and then through the S3 SDK. The existing copy still creates shared
  assets without overwriting them.
- The task checks each object's checksum and cache metadata, downloading bytes
  for composite checksums, before reusing [ImmutableS3Objects](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/ImmutableS3Objects.kt)
  to conditionally publish the versioned index. Its catalog now supplies the
  S3 SDK to the plugin build.
- [ClientPublicationTest](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTest.kt)
  exercises the task using TestKit, a fake CLI and an HTTP S3 fixture. Its
  concurrency scenario observes overlapping requests and published output;
  retry and composite scenarios exercise matching bytes; asset and index
  conflict scenarios show that publication stops without replacing existing
  content. These fixtures are not a production AWS retry.
- Successful releases exercise the deployed path and report phase durations.
  The live site's entry JavaScript returned HTTP 200; browser execution was not
  separately checked.

The whole-change review covered production ownership and data flow, test
assertions using Testmints and the repository testing guidance, and the changed
Gradle task and dependency against the applicable Gradle best-practices guidance.
The task uses declared inputs and TestKit, and the SDK version is catalogued.
No in-scope refactor was identified. Historical full-check and focused-test
results are recorded below; no production code changed during closeout.

## Execution Log

- 2026-12-08 — The maintainer accepted release measurements and the existing
  task-level retry and conflict tests as proportionate evidence. A production
  retry and browser execution check are not required for this performance
  change; neither is claimed as having occurred.
- 2026-12-08 — The maintainer authorized a production retry. Rebuilding the
  1.1.1011 tag with `-Pversion=1.1.1011` succeeded, but its index differed
  from the S3-published index and referenced different hashed assets. The
  release run retained CI evidence and test output, not the client distribution.
  No publication was attempted: the rebuilt payload would not establish a
  retry of the original bytes and could add unrelated shared objects.
- 2026-12-08 — Subsequent successful releases measured copy and verification
  at 3 s and 1 s ([run 48102873469](https://github.com/robertfmurdock/Coupling/actions/runs/48102873469)),
  4 s and 3 s ([run 48103674494](https://github.com/robertfmurdock/Coupling/actions/runs/48103674494)),
  and 3 s and 2 s ([run 48130299008](https://github.com/robertfmurdock/Coupling/actions/runs/48130299008)).
  On the same day the public site served version 1.1.1011 and its referenced
  entry JavaScript returned HTTP 200. This checks retrieval of that asset,
  not browser execution or a same-version publication retry.
- 2026-12-08 — Release `1.1.1005` in [Build run 48088535102](https://github.com/robertfmurdock/Coupling/actions/runs/48088535102)
  succeeded. `:client:uploadToS3` logged 3 s for copying and 79 s for asset
  verification, then published the versioned index. This exceeded the
  under-1-minute target. The same-version retry and post-release asset-load
  check remain unverified.
- 2026-12-08 — After the maintainer's approval recorded on this card, moved
  verification to AWS SDK for Java S3 `HeadObject`, still bounded to eight
  concurrent checks. Composite checksums use SDK `GetObject` and byte
  comparison. Uploads retain the CLI's `--no-overwrite` and checksum options;
  the versioned index retains its conditional create. Added the SDK dependency
  to the plugin's own catalog. TestKit now uses a local HTTP S3 fixture and
  checks concurrent requests, checksum mismatch, metadata, composite fallback,
  retry, and index safety. Focused publication tests pass.
- 2026-12-08 — An initial local `./gradlew check --max-workers=2` run failed
  at `:sdk:jsNodeTest` with local-service failures. The maintainer reran the
  full check successfully before this commit. The separate plugin check reports
  pre-existing import-order lint errors in `TestLogHelpers.kt`,
  `jstools.gradle.kts`, and `mp.gradle.kts`. No release has measured the new
  SDK implementation yet.
- 2026-12-08 — Read-only local comparison against already-published S3
  objects: 30 matching assets took 16.41 s with sequential `head-object`
  processes and 2.93 s with eight concurrent processes. The local production
  build has 158 assets present in the shared prefix; the sample did not measure
  recursive copy, checksum comparison, or the full release. The existing
  composite-checksum fallback uses one scratch filename, so concurrent checks
  must isolate downloads before parallel verification can be safe.
- 2026-12-08 — Repeated the read-only `head-object` comparison over all 158
  matching assets from that same local build: sequential calls took 89.98 s;
  eight concurrent calls took 13.44 s. Both passes used checksum-enabled heads
  against the published shared prefix. These timings exclude checksum parsing,
  byte fallback, and upload, and are not release measurements.
- 2026-12-08 — A temporary Python boto3 1.44.20 prototype queried the same
  158 matching assets with checksum-enabled heads: 10.68 s sequentially and
  1.49 s with eight concurrent calls, after client creation and listing. Client
  creation plus a paginated prefix listing took 2.48 s. These figures use a
  different SDK and runtime from Gradle and exclude parsing, fallback and copy;
  the listing alone cannot verify SHA256 or cache metadata. No dependency was
  added to the build.
- 2026-12-08 — Implemented bounded eight-way CLI verification with a separate
  temporary download per composite checksum and copy/verification phase timing.
  Publication still waits for all verification to succeed before writing the
  index. Release timing, a real publication, and a same-version retry remain
  outstanding; the read-only timings above do not establish the release target.
- 2026-12-07 — Opened from the CPL-74 build-time review. Starting evidence
  comes from Actions logs, a local production build, and read-only S3 calls.
- 2026-12-07 — Plan revised after maintainer review. Measurement,
  prototyping, and a no-new-dependency improvement come before any decision.
  Only adopting an SDK or another new build-logic dependency needs
  maintainer agreement.
- 2026-12-07 — The maintainer approved experimenting with the AWS SDK in
  build logic. Prototypes and measurements with it need no further sign-off.
  Shipping a new dependency still follows step 4.
