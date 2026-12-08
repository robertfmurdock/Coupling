# CPL-94 — The website's JVM CLI download serves a working distribution

**Work card protocol: 3**

## Goal and constraints

Make the "JVM" install link on the Contribution start page download a JVM CLI
distribution that runs. Today it gets an S3 403. Each release should publish the
Kotlin JVM distribution, the one `:cli:installJvmDist` installs, under the name
the server already redirects to. Keep the JS CLI download, the npm publication
and the release ordering unchanged. The JVM CLI needs Java 25 or newer with
hybrid TLS support ([CPL-79](../work_completed/CPL-79-JVM_CLI_HYBRID_TLS.md)),
so the install instructions must say so.

## Feature flow

`check` runs `:cli:verifyCliDownloads` on `:cli:s3CliDistributions`, which
syncs exactly the `jvmDistTar` (`coupling-cli.tgz`) and `jsCliTar`
(`coupling-cli-js.tgz`) archives into `cli/build/s3-cli/`. It requires exactly
those names and runs the extracted JVM `bin/coupling --version` on the Java 25
toolchain → `:release` finalizedBy `:cli:uploadToS3`
(`CliDownloadPublicationTask`) → each archive is put write-once at
`s3://assets.zegreatrob.com/coupling-cli/<version>/<name>` through the
`ImmutableS3Objects` helper shared with the client publisher
([CPL-81](../work_completed/CPL-81-SHARED_IMMUTABLE_CLIENT_ASSETS.md)) → user
opens `https://coupling.zegreatrob.com/latest-cli?type=jvm` →
[`CliRoute`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/CliRoute.kt)
redirects to `${CLI_URL}/coupling-cli.tgz` → user extracts it and runs
`coupling-cli/bin/coupling` on Java 25+ with hybrid TLS.

Before this card, `cli/build.gradle.kts` named the plain `distribution`
plugin's empty `distTar` as `coupling-cli.tgz`. It was NO-SOURCE, so
`uploadToS3`, which synced `jsCliTar`'s destination directory, published only
`coupling-cli-js.tgz`.

### Component map

```text
check ──▶ ( s3CliDistributions ) ──▶ ( verifyCliDownloads )
                                           │ exact names + JVM --version
                                           │ writes verified-cli-downloads.txt (sha256 + name)
release ──finalizedBy──▶ [ uploadToS3 = ( CliDownloadPublicationTask ) ]
                                           │ bytes match the record, then put-object --if-none-match *
                                  ( ImmutableS3Objects ) ◀── [ ClientPublicationTask ]
                                           │
             S3 coupling-cli/<version>/ (bucket policy denies overwrite/delete)
                                           ▲
             [ CliRoute ] /latest-cli?type=jvm|js ──302──┘
```

Rounded `( )` = introduced by this card; square `[ ]` = existing, changed or reused.

- [`jvmDistTar`](../../cli/build.gradle.kts) (Kotlin JVM binaries, changed in
  place): now named gzip `coupling-cli.tgz`. It replaced the empty
  `distribution` plugin's `distTar`, which was removed with the plugin.
- [`s3CliDistributions`](../../cli/build.gradle.kts) (introduced `Sync`): the
  exact upload set, `jvmDistTar` plus `jsCliTar`. Both the verifier and the
  publisher read this directory, and the local stack's `cli.localhost` serves it.
- [`VerifyCliDownloadsTask`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/VerifyCliDownloadsTask.kt)
  (introduced; registered as `:cli:verifyCliDownloads`, triggered by `check`
  and by `uploadToS3`'s input): requires exactly the names `CliRoute`
  redirects to. It then extracts the JVM archive and checks
  `bin/coupling --version` against the build version on the `.java-version`
  toolchain. It writes a record of the verified bytes. It's cacheable, so it
  stays up to date until the archives change.
- [`CliDownloadPublicationTask`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/CliDownloadPublicationTask.kt)
  (introduced; `:cli:uploadToS3`, finalizer of `:release`): takes the
  verifier's record as input and refuses archives whose bytes differ from it,
  then writes each archive to `coupling-cli/<version>/<name>` as
  `application/gzip`. It replaced
  `S3SyncTask`, which overwrote objects and was removed with its last use.
- [`ImmutableS3Objects`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/ImmutableS3Objects.kt)
  (extracted from `ClientPublicationTask`): conditional put; on
  `PreconditionFailed` it compares the existing bytes, reusing identical bytes
  and failing on different ones.
  [`ClientPublicationTask`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTask.kt)
  creates one per publication and uses it for the index put and the byte
  comparison.
- Bucket policy (maintainer-owned, outside the repo): CPL-81's three deny
  statements now also cover `coupling-cli/*`.
- [`CliRoute`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/CliRoute.kt)
  (unchanged): its file names are the contract `verifyCliDownloads` checks.

## Starting evidence (2026-12-07)

- `/latest-cli?type=jvm` returns 302 to
  `https://assets.zegreatrob.com/coupling-cli/1.1.993/coupling-cli.tgz`, which
  returns 403. `type=js` redirects to `coupling-cli-js.tgz`, which returns 200.
- `coupling-cli.tgz` returns 403 for every release checked (1.1.500, 700, 800,
  850, 900, 950 and 993), while `coupling-cli-js.tgz` returns 200 for each. The
  JVM download has been broken for a long time.
- Locally `:cli:distTar` and `:cli:distZip` report NO-SOURCE, while
  `:cli:jvmDistTar` builds `cli-jvm.tar` (91 entries, with `bin/` and `lib/`).
- [`ContributionStart.md`](../../client/src/jsMain/resources/com/zegreatrob/coupling/client/ContributionStart.md)
  links to `type=jvm` and says to unzip it and add `bin` to the PATH. It
  doesn't mention a Java requirement.

## Acceptance evidence

- [x] After a release, the `/latest-cli?type=jvm` redirect target returns 200
  and the downloaded archive prints `--version` on Java 25. Release `1.1.995`:
  200 as `application/gzip`, `coupling-cli version 1.1.995`, and
  `X25519MLKEM768` negotiated with production.
- [x] The task wiring is visible without a release: `verifyCliDownloads` checks
  the upload set in every `check`, locally and in CI.
- [x] The install instructions state the Java 25+ requirement and the
  hybrid-TLS refusal behavior.
- [x] Publication is write-once like the client's, enforced by the publisher
  and, after the maintainer's policy change, by the bucket.

## Outcome

The website's JVM download works again, for the first time in the releases
sampled. Each release checks its CLI downloads before upload and publishes them
write-once under `coupling-cli/<version>/`.

## Plan

Complete.

## Closeout review

Test walkthrough. Someone following the website's "JVM" link gets a CLI that
runs, and a release can't publish a missing or broken one, or change one it
already published.

- Real use: release `1.1.995`'s link returned 200, and the downloaded CLI ran
  and negotiated hybrid TLS with production (see the execution log).
- Before upload,
  [`downloads that run and report the build version are recorded as verified`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/VerifyCliDownloadsTaskTest.kt)
  runs the extracted launcher and checks the record it writes. Its stand-in
  exits unless `JAVA_HOME` points at a Java runtime, so the pass also proves
  the toolchain is handed over.
  [`downloads fail when the JVM archive the website redirects to is missing`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/VerifyCliDownloadsTaskTest.kt)
  is the original failure, and
  [`downloads fail when an unexpected file would be published`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/VerifyCliDownloadsTaskTest.kt)
  holds the "exactly" side. A stray file would otherwise be published
  write-once and never removed.
  [`downloads fail when the JVM CLI does not report the build version`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/VerifyCliDownloadsTaskTest.kt)
  catches a stale or mispackaged archive. With `jvmDistTar`'s name removed,
  the real `:cli:verifyCliDownloads` failed the same way.
- At publication,
  [`new release publishes each download create-only and preserves older releases`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CliDownloadPublicationTest.kt)
  checks that both archives land under the version with the create-only
  condition and gzip type, and that an older version's object is left alone.
  [`retrying a release with identical downloads reuses the published objects`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CliDownloadPublicationTest.kt)
  and
  [`a different download at a published version fails and keeps the published object`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CliDownloadPublicationTest.kt)
  cover the write-once contract.
  [`a rejected put fails even when the published bytes match, unless it is a precondition failure`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CliDownloadPublicationTest.kt)
  keeps real S3 errors such as AccessDenied from being taken as a reusable
  retry. Changing the helper's `&&` to `||` fails it.
  [`a download that differs from the verified bytes is not published`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/CliDownloadPublicationTest.kt)
  holds the verifier-to-publisher handoff. These scenarios run against the shared
  [fake AWS CLI](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/FakeAwsCli.kt),
  which honours `--if-none-match`. The unchanged
  [`ClientPublicationTest`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/ClientPublicationTest.kt)
  still passes on the extracted helper.
- The release ordering fixture in
  [`NpmPublicationTaskTest`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/js/NpmPublicationTaskTest.kt)
  now names `jvmDistTar`.

Whole-change refactor pass, run on `297cdea95..56bdfb20f` after the card was
reopened:

- `$gradle-best-practices`, scoped to the changed wiring and task classes. It
  found `avoid_depends_on`: `uploadToS3` used `dependsOn(verifyCliDownloads)`
  as a pure gate. The verifier now writes a record of the verified bytes,
  which the publisher takes as input and checks. That is real data flow, and
  `check` stops rerunning the JVM CLI when nothing changed. It also found
  `dont_hardcode_task_names` on `named<Tar>("jvmDistTar")`. Accepted: the
  Kotlin plugin exposes no constant or DSL for that task.
- `$testmints`. `VerifyCliDownloadsTaskTest` moved to setup/exercise/verify,
  like its sibling. The "exactly these files" contract gained its missing
  stray-file case. The publication scenarios were already strong against
  plausible regressions. Assertions stay with `kotlin.test`, which is this
  module's pattern; minassert is not a dependency here.
- An independent correctness and simplification review found no bugs. Fixed:
  - the missing case for a rejected put that isn't a precondition failure;
  - `ClientPublicationTask` built a new helper per call, and had one-line
    wrappers, now removed;
  - the `--version` output is decoded as UTF-8;
  - an inherited `JAVA_OPTS` no longer reaches the checked CLI;
  - local `cli.localhost` now serves `build/s3-cli` instead of
    `build/distributions`.

  Declined: a shared base class for the two publishers, which would be
  speculative with two users; adding the get-object error to the conflict
  message, a nit about message clarity only; and checking that
  `jvmArchiveName` is in `expectedFiles`, which the exact-set check already
  enforces.
- Architecture and code style: ownership and data flow match the published
  release artifacts convention, which now names the verification record.

Design notes and accepted gaps:

- The expected download names are written in `cli/build.gradle.kts`, with a
  comment pointing to `CliRoute`. No test ties the two together, so renaming one
  without the other would still pass `check`. Accepted: the names have been
  stable, and the post-release HEAD check would show a mismatch.
- `verifyCliDownloads` runs on the Java toolchain, so CI also needs a Java 25
  that offers `X25519MLKEM768`. Zulu 25 on CI passes today. A JDK regression
  there would block releases rather than ship a CLI that refuses to start.
- The real S3 upload and bucket policy behaviour are release observations; no
  S3 writes were made as tests.
- The write-once publication convention now lives in
  [Architecture: Published release artifacts](../context/ARCHITECTURE_CANONICAL.md#published-release-artifacts).

Adjacent observation, not in scope: on Java 25 the JVM launcher prints JNA
restricted-method (`--enable-native-access`) warnings before output. Fixed in
[CPL-97](CPL-97-JVM_CLI_NATIVE_ACCESS.md).

## Execution Log

- 2026-12-07 — Opened from the CPL-79 closeout observation that
  `:cli:installDist`/`distTar` have no sources. Production checks show the
  website's JVM download link is broken for every release sampled.
- 2026-12-07 — Slice: the release publishes the JVM distribution. `jvmDistTar`
  now writes gzip `coupling-cli.tgz`. A new `:cli:s3CliDistributions` `Sync`
  collects only that archive and `coupling-cli-js.tgz`, and `uploadToS3` syncs
  that directory, so stray files in `build/distributions` are no longer
  published. The empty `distribution` plugin was removed along with its
  `distTar`/`distZip`/`installDist` configuration. Its last use was that
  misnamed `distTar`, and no CI, release or docs reference remained. The
  `NpmPublicationTaskTest` ordering fixture now names `jvmDistTar`.
  Locally, the unpacked `coupling-cli.tgz` prints `--version` on Corretto
  25.0.5.1, and Java 22 fails with `UnsupportedClassVersionError`.
  `ContributionStart.md` states the Java 25+/hybrid-TLS requirement and the
  refusal message. The CLI README documents the S3 artifacts. Observation, not
  in scope: on Java 25 the launcher prints JNA restricted-method
  (`--enable-native-access`) warnings before output.
- 2026-12-07 — Representative local check before release, with
  `-Pversion=1.1.994-cpl94local` as CI passes it. `release --dry-run` resolves
  `:cli:jvmDistTar` → `:cli:s3CliDistributions` → `:cli:uploadToS3` as
  finalizers of `:release`. From the unpacked `coupling-cli.tgz` on Corretto
  25.0.5.1, `--version` prints the build version. `party list` with a
  well-formed unsigned token negotiates `X25519MLKEM768` with
  `coupling.zegreatrob.com` and gets the server's GraphQL error back. Not
  covered locally: an authenticated command, and the real S3 upload and
  redirect, which the post-release check owns.
- 2026-12-07 — Slice: guard against the same failure and adopt write-once
  publication. The failure had been silent because nothing ran the published
  archives before upload. `VerifyCliDownloadsTask` now fails `check` and the
  upload unless the upload directory holds exactly the two names `CliRoute`
  redirects to, and the extracted JVM CLI reports the build version on the
  toolchain. With `jvmDistTar`'s name removed, it fails with
  `found [cli-jvm.tgz, coupling-cli-js.tgz]`. At the maintainer's request,
  publication follows CPL-81's write-once contract. `CliDownloadPublicationTask`
  replaced `S3SyncTask`, which overwrote objects, and shares `ImmutableS3Objects`
  with the client publisher. `S3SyncTask`, its command builder and
  `DeploymentTaskCommandsTest` were removed. The CLI upload was their last
  use, and `grep` finds no remaining reference. `jvmDistTar` repacks
  byte-identically, so a retried release reuses objects rather than conflicting.
  Risk: CI's Zulu 25 must offer `X25519MLKEM768`, or `verifyCliDownloads`
  fails CI through the CLI's startup check.
- 2026-12-07 — Release `1.1.995`
  ([run 47962902359](https://github.com/robertfmurdock/Coupling/actions/runs/47962902359))
  ran `verifyCliDownloads` on CI's Zulu 25 and the write-once `uploadToS3`.
  `/latest-cli?type=jvm` redirects to
  `coupling-cli/1.1.995/coupling-cli.tgz`, which returns 200 as
  `application/gzip`, and `type=js` also returns 200. The downloaded archive
  prints `coupling-cli version 1.1.995` on Corretto 25.0.5.1 and negotiates
  `X25519MLKEM768` with production. The user-visible outcome is confirmed.
- 2026-12-07 — The maintainer extended CPL-81's three deny statements to
  `coupling-cli/*` through CloudShell. Readback shows the CloudFront
  `GetObject` grant unchanged and the create-only and delete denials covering
  `coupling/*` and `coupling-cli/*`. No write attempt was made solely for
  testing. Completed the closeout review, then closed.
- 2026-12-07 — Reopened. The closeout skipped the whole-change refactor pass:
  `$gradle-best-practices` and `$testmints` never ran on the whole change, and
  the closeout review gave no sign of it. The card wasn't actually done, so
  the pass belongs here rather than on a follow-up card. The closeout guidance
  now makes the pass its own step, with a record of what ran.
- 2026-12-07 — Commit convention, prompted by this card's commits. Card commits
  used bare `CPL-N …` subjects by habit; 113 of the last 300 did. No guidance
  required it, and digger never recorded them. Its default story ID pattern,
  `\[(?<storyId>.*?)\]`, needs brackets and matches anywhere in the message.
  The 1,782 historical story IDs were the automation subject tags
  `create-pull-request` and `update-deps`, plus body noise: `bot` from
  `dependabot[bot]` trailers and package names from Dependabot's Markdown
  links. Tagger can write its defaults with `generate-settings-file`, but
  digger has no settings file, so the pattern can only be set per build.
  Filed [ze-great-tools#410](https://github.com/robertfmurdock/ze-great-tools/issues/410).
  The maintainer chose bracketed subjects with Coupling's own pattern, and
  counts the two dependency-update streams as story IDs. The root build sets
  `^\[(?<storyId>CPL-\d+|update-deps|create-pull-request)\]`. AGENTS.md
  states the convention, and its home is
  [Architecture: Commit subjects and contribution data](../context/ARCHITECTURE_CANONICAL.md#commit-subjects-and-contribution-data).
  On the full history, the pattern records 1,706 story IDs, all from the two
  automation streams, with no body matches. A throwaway repository confirmed
  that a `[CPL-7]` subject is captured and a `[CPL-3]` mention in the body is
  not. Data already uploaded to Coupling is unchanged, because CI uploads only
  the current contribution. While verifying, found that `allContributionData`
  stays UP-TO-DATE after new commits and pattern changes: its settings are
  `@Internal`, and the task is cacheable. Filed
  [ze-great-tools#411](https://github.com/robertfmurdock/ze-great-tools/issues/411).
  CI's `currentContributionData` reruns every time, so it isn't affected.
- 2026-12-07 — Slice: whole-change refactor pass (see the closeout review).
  Publication now takes the verifier's record of verified bytes instead of
  using `dependsOn`, and the verifier is cacheable. Verified locally: a
  second `:cli:verifyCliDownloads` run is UP-TO-DATE. `:cli:uploadToS3 --dry-run`
  still pulls in verification through its input, and the `release` graph still
  runs verification before `:release` and upload after it. Completed the
  closeout review, then closed.
