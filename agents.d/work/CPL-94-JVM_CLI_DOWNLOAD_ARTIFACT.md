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

- After a release, a HEAD request to the `/latest-cli?type=jvm` redirect
  target returns 200. The downloaded archive unpacks to a `bin/coupling` that
  prints `--version` on Java 25. This covers the user-visible outcome. Normal
  delivery produces it, and it needs no maintainer action.
- The task wiring is visible without a release. Locally the `uploadToS3`
  source contains `coupling-cli.tgz` with the JVM distribution's contents.
- The install instructions state the Java 25+ requirement and the
  hybrid-TLS refusal behavior.

## Plan

1. **Extend the bucket policy (maintainer, CloudShell).** Then run the
   closeout review and close.

Decision for the maintainer: CPL-81's bucket policy enforces create-only writes
and denies deletes only for `coupling/*`. Extending its deny resources to
`coupling-cli/*` would enforce the CLI publisher's write-once contract at the
bucket too. Only the owner can change the bucket policy. Until then, the
publisher's conditional put is the only guard.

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
