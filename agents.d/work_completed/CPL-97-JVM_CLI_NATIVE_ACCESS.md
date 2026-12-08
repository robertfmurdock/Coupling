# CPL-97 — The JVM CLI runs without native-access warnings

**Work card protocol: 3**

## Goal and constraints

On Java 25, every JVM CLI command prints four `WARNING:` lines to stderr
before its output. The warnings are triggered by JNA calling `System.load`,
which has been a restricted method since Java 24 (JEP 472). The last line
says these calls "will be blocked in a future release unless native access is
enabled". JNA comes in through Mordant (Clikt's terminal library), which
probes the terminal at startup, and through `ksafe`'s keychain storage. A
future Java that denies native access by default would therefore break the
CLI's terminal handling and its stored credentials.

Grant native access in the launcher, so the CLI runs quietly now and keeps
working when the default becomes deny. Keep the JS CLI, the start script's
name, and the Java 25+ hybrid-TLS check
([CPL-79](../work_completed/CPL-79-JVM_CLI_HYBRID_TLS.md)) unchanged.

## Feature flow

User runs `coupling-cli/bin/coupling <command>` → the start script
(`startScriptsForJvm`, a `CreateStartScripts`) launches the JVM with its
default JVM options → `MainKt` → Clikt and Mordant probe the terminal through
JNA (`System.load`) → the command runs. The fix adds
`--enable-native-access=ALL-UNNAMED` to the start script's default JVM
options. `:cli:verifyCliDownloads` ([CPL-94](../work_completed/CPL-94-JVM_CLI_DOWNLOAD_ARTIFACT.md))
runs the packaged launcher on the toolchain and is where the guard lives.

## Acceptance evidence

- [x] How it escaped: the only automated run of the packaged CLI,
  `verifyCliDownloads`, checked stdout and ignored stderr. The guard: it now
  also requires `--version` to write nothing to stderr. On the unfixed archive
  it failed with the JNA warning; after the fix it passes.
- [x] The released archive prints only the version on Java 25. Release
  `1.1.1000` ([run 47976197246](https://github.com/robertfmurdock/Coupling/actions/runs/47976197246))
  ran the guard on CI's Zulu 25 before upload. The archive downloaded through
  `/latest-cli?type=jvm` prints `coupling-cli version 1.1.1000` on Corretto
  25.0.5.1, and stderr is empty for `--version` and `--help`.

## Outcome

The JVM CLI starts with native access granted, so it runs without JVM warnings
on Java 25 and won't be broken by a future deny-by-default. Verification fails
on any stderr output from `--version`.

## Plan

Complete.

## Closeout review

Component map, using the build and release stages: trigger → build task →
verification → publication → consumer.

- [`startScriptsForJvm`](../../cli/build.gradle.kts) (existing
  `CreateStartScripts` block, changed in place) now sets `defaultJvmOpts`. The
  flag reaches `bin/coupling` and `coupling.bat` through `DEFAULT_JVM_OPTS`,
  inside the `jvmDistTar` archive.
- [`VerifyCliDownloadsTask`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/deploy/VerifyCliDownloadsTask.kt)
  (from CPL-94, extended) captures the launcher's stderr and fails unless it's
  empty, before writing the verification record that publication requires.
- Publication and the website download are unchanged.

Test walkthrough. Someone running the downloaded JVM CLI sees only the
command's output:

- Real use: the 1.1.1000 download is quiet on Java 25 (see Acceptance evidence).
- [`downloads fail when the JVM CLI writes warnings to stderr`](../../coupling-plugins/src/test/kotlin/com/zegreatrob/coupling/plugins/deploy/VerifyCliDownloadsTaskTest.kt)
  uses a stand-in launcher that reports the correct version and writes the
  JEP 472 warning to stderr, so only the new rule can fail it. It failed
  before the check existed. The real `:cli:verifyCliDownloads` on the unfixed
  archive failed the same way.

Whole-change refactor pass, over `f9a5706ab`:

- `$gradle-best-practices`: the change adds no task or wiring. It sets one
  property in an existing `withType<CreateStartScripts>` block, and the
  verifier gains no inputs, so there were no findings.
- `$testmints`: the new scenario isolates its condition, as described above,
  and follows the file's setup/exercise/verify pattern. No changes.
- Correctness: stdout and stderr are captured separately, and the existing
  scenarios' stand-in writes nothing to stderr, so they still isolate their
  own rules. The flag is documented in the CLI README's JVM runtime section.
  No new convention needed a guidance home.

## Execution Log

- 2026-12-07 — Opened from the CPL-94 closeout's adjacent observation.
  Dependency check: JNA 5.19.1 arrives through `mordant-jvm-jna` (Clikt) and
  `jna-platform` (`ksafe`).
- 2026-12-07 — Slice: guard and fix. `VerifyCliDownloadsTask` now captures
  the launcher's stderr and fails unless it's empty. The new TestKit scenario
  failed before that check existed. The real `:cli:verifyCliDownloads` then
  failed on the current archive with
  `JVM CLI download must not write to stderr, got: WARNING: A restricted method in java.lang.System has been called`.
  The `CreateStartScripts` block now sets
  `defaultJvmOpts = listOf("--enable-native-access=ALL-UNNAMED")`, and the
  packaged `bin/coupling` and `coupling.bat` carry it in `DEFAULT_JVM_OPTS`.
  On Corretto 25.0.5.1, `--version` writes only the version to stdout with an
  empty stderr. `--help` and a networked `party list` print no `WARNING:`
  lines.
- 2026-12-07 — Release `1.1.1000` confirmed the outcome (see Acceptance
  evidence). Completed the closeout review, then closed.
