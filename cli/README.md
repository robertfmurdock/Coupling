# CLI packaging

`./gradlew :cli:verifyNpmPackage` produces a real npm tarball at
`cli/build/npm/coupling-cli.tgz`, installs it in an isolated consumer, and checks
`coupling --version` and `coupling --help` from an unrelated working directory
without application credentials. This verification also runs in `check` and
before `:cli:publish` or `:cli:jsPublish`. Publication uses that exact tarball.

The installed JS CLI reads its package manifest version, independently of the
working directory and `COUPLING_VERSION`. JVM distributions retain the generated
application version.

Each release publishes the archives collected by `:cli:s3CliDistributions` to
`s3://assets.zegreatrob.com/coupling-cli/<version>/`: the JVM distribution as
`coupling-cli.tgz` and the `jsCliTar` distribution as `coupling-cli-js.tgz`. The
website's `/latest-cli?type=jvm` and `?type=js` links redirect to them.
`:cli:verifyCliDownloads` runs in `check`. It requires exactly those two files,
then extracts the JVM archive and checks that `bin/coupling --version` reports
the build version on the build's Java toolchain and writes nothing to stderr. It records each verified
archive's SHA-256, and stays up to date until the archives change. The upload
takes that record as input and refuses archives whose bytes differ from it. The
upload is write-once, like the client's: identical bytes reuse a published
object, and different bytes at a published version fail. The local stack's
`cli.localhost` serves the same `build/s3-cli` directory.

## JVM runtime

The JVM CLI distribution (`./gradlew :cli:installJvmDist`) is compiled for
Java 25, the build's toolchain, so older runtimes fail at class load with
`UnsupportedClassVersionError`. At startup the launcher also checks that the
runtime's default TLS offers hybrid post-quantum key exchange
(`X25519MLKEM768`), which Coupling's API domains accept. If it doesn't, the CLI
exits with a message naming the running version. The check covers the whole CLI,
including `--help` and `--version`.

The start script passes `--enable-native-access=ALL-UNNAMED`. JNA loads
native libraries for Mordant's terminal detection and `ksafe`'s keychain, and
since Java 24 that is a restricted method. Without the flag, every command
prints JVM warnings, and a future Java that denies native access by default
would break both.

The CLI checks for the TLS group, not a version number, because support arrived
through backports. Corretto 25.0.5.1 LTS and Corretto 27 negotiate it, while
early Java 25 updates may not. Setting `jdk.tls.namedGroups` to a list without
`X25519MLKEM768` also triggers the refusal. The JS CLI from npm keeps its
existing Node requirements.

To confirm the negotiated group, run a command with
`JAVA_OPTS=-Djavax.net.debug=ssl:handshake` and read the `named group` under the
ServerHello `server_share`.

## Comparing with npm

`./gradlew :cli:compareNpmPackage` verifies the packed consumer, resolves npm
`latest` once, fetches that exact version, and reports equality or changed paths.
It never publishes. Registry, metadata, fetch, and archive errors fail the task;
there is no automatic first-publication exception. npm uses the existing registry
and authentication configuration.

`:cli:publish` and `:cli:jsPublish` perform that comparison afresh on every attempt.
Equal packages succeed without invoking `npm publish`; changed packages publish
the verified and compared tarball. Snapshots retain their publication exclusion.
The registry decision is never reused from Gradle's build or configuration cache.

Equality compares package-relative file paths, contents, and executable bits.
Manifest JSON is compared structurally, ignoring only top-level `version`.
Dependencies (including development dependencies), executable metadata,
documentation, compiled shared modules, and source maps count. Archive ordering,
timestamps, ownership, directory entries, and non-executable mode bits do not.

Application versions, Git tags/releases, deployments, JVM distribution and S3
uploads remain independent of npm equality. npm versions may lag application
versions or have gaps. Existing publication ordering remains: an npm failure does
not undo an application tag or deployment that already completed.

The CLI production linker currently keeps `kotlinx.coroutines.channels.Channel`
and disables member-name minification. Kotlin 2.4.21 otherwise emits unstable
interface order when DCE expands this removed interface; keeping it with minified
member names also produces mismatched iterator calls. Re-evaluate this scoped
workaround when upgrading Kotlin, using independently linked tarballs and the
packed-consumer check. It adds approximately 97 KB to the compressed package.
