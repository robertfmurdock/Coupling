# Local Integration Environment

Read when running endpoint, SDK integration or E2E tests, starting the local
stack, or diagnosing their credentials. [Testing](TESTING.md) owns choosing
the test boundary.

Gradle-run SDK integration tests (`:sdk:jsNodeTest` and `:sdk:jvmTest`) read
Standard SecureString parameters `/local/COUPLING_PRIMARY_TEST_PASSWORD`,
`/local/COUPLING_ALT_TEST_PASSWORD`, and `/local/COUPLING_E2E_TEST_PASSWORD`
from AWS SSM using the configured AWS identity. The primary, alternate, and E2E
accounts are distinct. Browser/E2E tasks use only the E2E parameter.

Passwords are fetched when a consuming test task executes and injected through
its existing environment variable names; inherited password values are overridden.
Task discovery and unrelated tasks do not fetch these SDK passwords. Run
`./gradlew check` from an ordinary shell; no fish password exports are required.
Use the fixture's Gradle entry point so the harness handles test credentials.
For a deployed smoke test, first verify that the entry point supports the
target and that its setup preserves unrelated parties. The standard SDK
integration bootstrap targets localhost and deletes parties visible to its test
accounts. A deployed check needs a fixture that owns one disposable party and
cleans up only that party. Keep credential handling in the fixture harness.

Run `./gradlew :e2e:sandboxWebSocketSmoke --rerun` for the opt-in deployed
sandbox check. Force a fresh run because changes to the deployed service
can leave the Gradle task up to date. It uses Gradle's existing E2E credential provider and the disposable-party
fixture. It verifies API readback, presence, pair-assignment broadcast, disconnect,
reconnect, and cleanup. The ordinary `check` suite stays local.

## Reuse the local stack

Use the persistent Compose services for routine tests and diagnostic probes.
Let the existing Gradle tasks handle startup and readiness. Look up a running
container by Compose project and service when a check needs to inspect it or
run a command inside it. Leave shared services running after the check.

Isolate only the part that would disrupt another user of the stack or
requires incompatible settings. For example, repeat HTTPS health checks
on the running Caddy. Use a separate Caddy for an outage experiment that
disconnects it from Express. See the [CPL-140 incident](../failure-log.md#2027-01-01--duplicated-caddy-for-a-routine-health-check).

## Startup and credentials

The endpoint suites start Express, Caddy, and local DynamoDB automatically.
To start the same stack for development, run `./gradlew :server:start` and
open `https://localhost`. This builds the server and client and verifies
HTTPS through Caddy. Start Docker first and keep ports 80, 443, 3000, and
8000 free. Caddy stores its CA at
`~/caddy_data/caddy/pki/authorities/local/root.crt`. Trust that CA in your
browser for manual use. SDK JVM verification installs it in the test JDK.
Playwright's Node process reads that CA through `NODE_EXTRA_CA_CERTS`.
Playwright Chromium uses the trusted Caddy root in the macOS Keychain or imports
it into an isolated NSS database on Linux. Linux runs need `certutil`
(`libnss3-tools` on Debian and Ubuntu). For other browsers, configure the
browser's trust store to trust the Caddy root before running the suite.
`./gradlew :composeDown` stops the stack and resets the ephemeral DynamoDB
state. The CA persists on the host.

Express startup retrieves `/prerelease/stripe_pk` and `/prerelease/stripe_sk`
from SSM using the configured AWS identity.

Local and CI identities need `ssm:GetParameters` on the named parameters and
decryption access to their encryption key. Missing/blank parameters fail with the
parameter name; AWS lookup failures ask you to check credentials and access.
Follow the [AWS diagnosis](AGENT_ENVIRONMENT.md#aws-sso-and-gradle-daemons) before
changing profiles or authentication behavior. If lookup succeeds but SDK tests
receive HTTP 401, verify that the named parameter belongs to the correct test
account. Do not print passwords, copy them into files, or substitute the E2E
password for a primary/alternate password. Test-account passwords are separate
from AWS credentials.
