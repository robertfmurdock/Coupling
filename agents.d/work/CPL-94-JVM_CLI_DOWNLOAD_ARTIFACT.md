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

Release (`:release` finalizedBy `:cli:uploadToS3`) → `S3SyncTask` copies
`cli/build/distributions/` to
`s3://assets.zegreatrob.com/coupling-cli/<version>/` → user opens
`https://coupling.zegreatrob.com/latest-cli?type=jvm` →
[`CliRoute`](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/CliRoute.kt)
redirects to `${CLI_URL}/coupling-cli.tgz` → user unpacks it and runs
`bin/coupling`.

Where it breaks: [`cli/build.gradle.kts`](../../cli/build.gradle.kts) configures
the plain `distribution` plugin's `distTar` as `coupling-cli.tgz` and makes
`uploadToS3` depend on it. That `main` distribution has no contents, so
`distTar` and `distZip` are NO-SOURCE and write nothing. The real JVM
distribution comes from the Kotlin `jvm { binaries { executable } }` tasks
(`jvmDistTar`, `installJvmDist`), and `uploadToS3` doesn't depend on them.
`uploadToS3` uploads `jsCliTar`'s whole destination directory, so it publishes
only `coupling-cli-js.tgz`, plus anything else that happens to be in that
directory.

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

1. **Publish the JVM distribution under the redirect's name.** Make the Kotlin
   JVM distribution produce a gzip-compressed `coupling-cli.tgz` in the
   directory `uploadToS3` syncs, and wire `uploadToS3` to depend on it. Delete
   the empty `distribution`-plugin configuration (`distTar`/`distZip` and
   `installDist`), and the plugin itself if nothing else needs it. Check the
   `:distTar` fixture in `NpmPublicationTaskTest` and keep the npm publication
   ordering. Consider pointing `uploadToS3` at an explicit set of artifacts, so
   stale files in `build/distributions` aren't published. Follow the
   [Gradle playbook](../context/GRADLE_PLAYBOOK.md) and review with
   `$gradle-best-practices`.
2. **Update the install instructions.** Add the Java 25+ requirement to the
   JVM section of `ContributionStart.md` and link the CLI README's JVM runtime
   section if that fits.
3. **Confirm after the next release.** Record the 200 and the `--version`
   check here, then close.

Decision for the maintainer, only if they want it: drop the JVM download
instead of fixing it, and keep the JS and npm CLIs. The plan assumes the fix.

## Execution Log

- 2026-12-07 — Opened from the CPL-79 closeout observation that
  `:cli:installDist`/`distTar` have no sources. Production checks show the
  website's JVM download link is broken for every release sampled.
