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

- How it escaped: the only automated run of the packaged CLI,
  `verifyCliDownloads`, checks stdout and ignores stderr. The guard: it also
  requires `--version` to write nothing to stderr. On today's archive that
  fails with the JNA warnings, and it passes after the fix.
- The released archive's `bin/coupling --version` prints only the version on
  Java 25. The guard checks this on every `check`, and CI runs it before each
  upload, so a successful release establishes it.

## Plan

1. **Fail verification on stderr output, and grant native access.** Add the
   stderr requirement to `VerifyCliDownloadsTask` with a TestKit scenario, and
   confirm the real `:cli:verifyCliDownloads` fails on the current archive.
   Then set the start script's default JVM options so it passes. One slice:
   the guard alone would fail `check`.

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
