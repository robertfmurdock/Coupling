# CPL-79 — Enable hybrid TLS on the JVM CLI path

**Work card protocol: 2**

## Goal and constraints

Provide a supported JVM CLI runtime/configuration that negotiates hybrid TLS
with Coupling's REST custom domain. Preserve CLI commands, certificate checking
and authentication. Keep the JavaScript CLI path unchanged. Do not assume this
requires upgrading the entire Gradle build or every user's JVM.

## Feature flow

JVM CLI launcher (Java 25 class files) → hybrid TLS capability check →
existing CLI commands → existing SDK HTTP client → runtime default TLS → REST
custom domain. The endpoint already supports hybrid exchange. See the
[transport findings](../context/POST_QUANTUM_TRANSPORT.md).

### Component map

- **Runtime requirement check** (introduced):
  [`SupportedRuntime.jvm.kt`](../../cli/src/jvmMain/kotlin/com/zegreatrob/coupling/cli/SupportedRuntime.jvm.kt).
  `requireSupportedRuntime()` reads the default `SSLContext`'s named groups.
  If `X25519MLKEM768` is missing, it prints the message from
  `unsupportedRuntimeMessage` (naming the running version) to stderr and exits
  with status 1. The JS actual in
  [`SupportedRuntime.js.kt`](../../cli/src/jsMain/kotlin/com/zegreatrob/coupling/cli/SupportedRuntime.js.kt)
  does nothing.
- **CLI entry point** (changed in place):
  [`Main.kt`](../../cli/src/commonMain/kotlin/com/zegreatrob/coupling/cli/Main.kt)
  `main` calls the check before it builds the Clikt command tree. `cli()`
  doesn't call it, so the command tests don't depend on the TLS configuration
  of the JVM running them.
- **Build toolchain** (changed in place): `jvmToolchain` in
  [`KotlinConventions.kt`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/conventions/KotlinConventions.kt),
  the test-log-tools launcher in
  [`TestLogHelpers.kt`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/testlogging/TestLogHelpers.kt)
  the certifier `installCert` `jdkSelector` in
  [`sdk/build.gradle.kts`](../../sdk/build.gradle.kts), and every workflow's
  `setup-java` moved from Java 22 to Java 25, the current LTS release. The
  certifier selector puts the local Caddy CA into the JDK the SDK tests use.
  Leaving it at 22 made the SDK JVM tests fail PKIX validation against
  `https://localhost`.
- **Java version source** (introduced): the root `.java-version` now holds the
  major version. `javaMajorVersion()` in
  [`JavaMajorVersion.kt`](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/util/JavaMajorVersion.kt)
  supplies it to the toolchain conventions, the test-log-tools launcher and the
  certifier. The workflows use `java-version-file: .java-version`. A future
  upgrade is a one-file change.
- **TLS and the HTTP client** (reused unchanged): no TLS code or configuration
  was added. The default named groups of Corretto 25.0.5.1 and 27 put
  `X25519MLKEM768` first, and the existing client uses them.

## Acceptance evidence

- **Met.** On 2026-12-07 a real `coupling party list --env=sandbox` run from
  `:cli:installJvmDist`, with `COUPLING_CLI_ACCESS_TOKEN=invalid-synthetic` and
  `-Djavax.net.debug=ssl:handshake`, had these results:
  - **Corretto 25.0.5.1.2 LTS and 27.0.1.1.4.** The ClientHello offered
    `[X25519MLKEM768, x25519, …]` to `sandbox.coupling.zegreatrob.com`, and
    the ServerHello `server_share` selected `X25519MLKEM768` (TLS 1.3).
  - **Corretto 22 (before the change).** The same request negotiated `x25519`.
  - **Corretto 22 (after the change).** The CLI fails at class load with
    `UnsupportedClassVersionError` because its class files target Java 25.
  - **Corretto 25 with `-Djdk.tls.namedGroups=x25519,secp256r1`.** The CLI
    refused to start with the runtime message and exited with status 1.

  Certificate checking was unchanged. Neither run mutated production data.
- **Met.** The new `SupportedRuntimeTest` covers a runtime with and without
  the hybrid group. Existing CLI and SDK checks run under `./gradlew check`.
  This passed locally on Java 25. It also passed in GitHub Actions
  [Build run 47952179113](https://github.com/robertfmurdock/Coupling/actions/runs/47952179113)
  for `5bbd2455a`, where `setup-java` read `.java-version` and installed Zulu
  25.0.5.1, and Build + Release and Deploy Dashboard succeeded.
- **Met.** The [CLI README](../../cli/README.md#jvm-runtime) documents the
  runtime requirement, the compatibility limits and how to verify the
  negotiated group.

## Outcome

The build's minimum Java is now 25, the current LTS release. The JVM CLI also
refuses any runtime whose default TLS lacks `X25519MLKEM768`. The maintainer
approved raising both minimums because few people use the JVM CLI. A current
Java 25 LTS update or newer negotiates hybrid TLS without any TLS configuration.
The JS CLI is unchanged.

Remaining scope: none on this card. See the closeout notes below for adjacent
observations.

## Closeout review

Test walkthrough. Someone running the JVM CLI gets post-quantum key exchange, or
an explicit refusal that tells them what to install.

- Real use: the sandbox handshake traces above show hybrid negotiation on
  Java 25 LTS and 27. Java 25 with the hybrid group removed is refused at
  startup, and Java 22 can't load the classes.
- At the requirement boundary,
  [`runtimeWithoutHybridTlsIsRejectedWithItsVersion`](../../cli/src/jvmTest/kotlin/com/zegreatrob/coupling/cli/SupportedRuntimeTest.kt)
  checks that a runtime without the hybrid group is rejected with a message
  naming the running version and both remedies.
  [`runtimeOfferingHybridTlsIsAccepted`](../../cli/src/jvmTest/kotlin/com/zegreatrob/coupling/cli/SupportedRuntimeTest.kt)
  checks that a runtime offering the group passes.
- No automated test covers the `exitProcess` wiring in `requireSupportedRuntime`.
  It was verified manually with the installed distribution.

Design notes:

- **Check for the TLS group, not a version number.** Hybrid TLS reached Java 25
  through an update backport, so early 25 updates may lack it, and vendors
  differ. Checking the default named groups tests the property we need. Java 27,
  not an LTS release, was the first proposed minimum. It was dropped after
  Corretto 25.0.5.1 LTS was shown to negotiate hybrid.
- **Runtimes older than 25 get no custom message.** They fail at class load,
  before the check runs. The README documents the `UnsupportedClassVersionError`.
- **Check in `main`, not inside the commands.** Tests call `cli()` directly, so
  they don't depend on the TLS configuration of the JVM running them.

Adjacent observations, now owned by follow-up cards:

- `:cli:installDist` and `distTar` belong to the plain `distribution` plugin.
  They have no sources (`installDist` reported NO-SOURCE). The usable JVM
  install is `:cli:installJvmDist`, so a stale `build/install/cli-jvm` from an
  earlier run can look current. The website's JVM download is broken as a result.
  [CPL-94](../work/CPL-94-JVM_CLI_DOWNLOAD_ARTIFACT.md) owns the fix.
- The sandbox API returned HTTP 500, not 401, for an invalid bearer token on
  every runtime.
  [CPL-95](../work/CPL-95-INVALID_TOKEN_UNAUTHORIZED_RESPONSE.md) owns the fix.

## Execution log

- Created from CPL-77's observed classical JVM CLI handshake. Oracle documents
  hybrid TLS in JDK 27; the exact distribution and packaging choice remains to
  be established. Primitive ML-KEM support alone is not sufficient evidence.
- 2026-12-07. The maintainer approved requiring a newer Java for the JVM CLI.
  The unchanged CLI build negotiated `X25519MLKEM768` on Corretto 27.0.1.1.4
  (installed locally with sdkman) and `x25519` on Corretto 22, so no TLS
  configuration was needed. Added the Java 27+ startup check, its unit test and
  the README section, and verified the refusal on 22 and hybrid negotiation on
  27 with the rebuilt `:cli:installJvmDist`.
- 2026-12-07. The maintainer chose Java 25 (current LTS) as the general minimum
  and dropped compiling for 22. Corretto 25.0.5.1.2 LTS negotiated
  `X25519MLKEM768`, so the startup check now tests for the hybrid group instead
  of Java 27. Moved the toolchain, test-log-tools launcher and CI `setup-java`
  to 25. Verified 22 fails at class load, 25 and 27 negotiate hybrid, and 25
  with the group removed is refused.
- 2026-12-07. At the maintainer's request, put the Java major version in a single
  root `.java-version` that Gradle and `setup-java` both read. Confirmed by
  the passing CI build, then closed.
