# CPL-123 — Report CLI authentication failures as a clear error

**Work card protocol: 3**

## Time

Started 2026-12-21 at approximately 12:20 EST (local clock).

**Initial estimate (2026-12-14; low confidence): 4 hours.** Covers one
common-code change to how party commands surface SDK failures, a blank-token
check, and CLI tests on both platforms. Assumes Apollo's HTTP failure exposes
the status code without platform-specific unwrapping. Largest uncertainty is
whether JS and JVM present the exception identically through
`dataAssertNoErrors`. No comparable completed card exists for CLI error
handling, so this is not calibrated.

## Goal and constraints

When the Coupling API rejects the CLI's access token, the command should print
one actionable line and exit non-zero, instead of a coroutine-internals stack
trace. Today `coupling party list` with a rejected token prints:

```text
ERROR: [ActionLogger] Error executing GqlQuery, Caused by: 'An exception happened', Caused by: 'Http request failed with status code `401`'
      throw error;
    at $.new_kotlinx_coroutines_CoroutinesInternalError_8vs9mw_k$ (...)
    ...
```

The status code is buried, nothing suggests `coupling login` or
`COUPLING_CLI_ACCESS_TOKEN`, and on JS the failure is reported as "Fatal
exception in coroutines machinery".

Constraints:

- Keep the non-zero exit status. Scripts and CI rely on it.
- Keep `CliktError` as the CLI's error contract (already used for
  "Party not found." in `party/PartyDetails.kt` and others) so Clikt
  prints the message and sets the status.
- `LoggingActionPipe` keeps logging and rethrowing; this card changes what the
  command reports, not action logging.
- Other non-auth failures (5xx after retries, network errors) may keep their
  current behavior unless the same handling covers them without
  special-casing.

## Findings

- Clikt's `main()` only handles `CliktError`. No CLI code catches anything
  else (`cli/.../Main.kt`, `WithSdk.kt`).
- On JS, `suspend fun main` runs on `EmptyContinuation`. An exception
  resumed from a kotlinx-coroutines `DispatchedTask` is wrapped as
  `CoroutinesInternalError` and rethrown via `setTimeout(() => { throw error })`,
  which explains the stack shape. JVM is expected to print a plain stack trace
  (not observed).
- The 401 starts as Apollo's `ApolloHttpException`, rethrown by
  `dataAssertNoErrors` in `sdk/.../SdkGraphQueryDispatcher.kt` (and
  `SdkSaveContributionCommandDispatcher.kt`).
- `getAccessToken()` (`Main.kt`) uses `getEnv(...) ?: loadTokens()`. A
  set-but-empty `COUPLING_CLI_ACCESS_TOKEN` (an unavailable CI secret) is
  sent as `Bearer ` and produces the 401, instead of the existing "You are
  not currently logged in." path.
- The existing not-logged-in path in `loadSdk` prints a message but
  `withSdk` returns normally, so the command exits 0. Every command that
  needs a login (all `party` subcommands) goes through `withSdk`; the root
  command, `login` and `config` do not.

## Feature flow

```text
coupling party <command>
  → CouplingCli / party subcommand (Clikt)
  → withSdk(env, echo, sdkProvider) ── getAccessToken(): env var (blank → absent) or stored tokens
  → ActionCannon<CouplingSdkDispatcher>.fire(GqlQuery | SaveContributionCommand)
  → LoggingActionPipe (logs, rethrows)
  → SdkGraphQueryDispatcher.dataAssertNoErrors ── HTTP 401 → ApolloHttpException
  ← withSdk converts the auth failure to CliktError(<actionable message>, statusCode = 1)   ← this card
  ← Clikt main(): prints message, exits 1
```

Exercisable today through `cli(cannon).test("party list")` with a
`StubCannon` that throws the SDK failure.

## Acceptance evidence

- A CLI test in `cli/src/commonTest/.../party/` (following
  `PartyListCLITest.kt`) where the cannon fails the way a 401 does asserts
  status 1 and output naming the rejected token and the remedy (`coupling
  login` or `COUPLING_CLI_ACCESS_TOKEN`). It runs on JS and JVM through
  `./gradlew :cli:check`. This is the one guard for the failure that
  happened. It escaped because CLI error tests only covered `CliktError`
  paths, and Clikt's `test()` lets any other exception escape.
- A test that a blank `COUPLING_CLI_ACCESS_TOKEN` takes the not-logged-in
  path rather than sending an empty bearer token.
- A test that a `party` command with no token exits 1 with the
  not-logged-in message, and an existing root-command test still shows the
  informational message with status 0.
- Optional, not required: run the published JS CLI against production with an
  invalid token and record the output.

## Plan

1. Record and commit the start timestamp.
2. Slice: a blank env token is treated as absent, and `loadSdk`'s
   not-logged-in path becomes a `CliktError` (status 1) so commands that
   need a login fail. The root command's informational message and the
   `login` and `config` commands are unchanged. Test first in the CLI test
   suite.
3. Slice: `withSdk` converts an SDK authentication failure into a
   `CliktError` with the actionable message. Prefer catching at `withSdk`
   (one owner, testable through `cli(cannon).test`) over a catch around
   `cli().main()` in `Main.kt`, which the CLI tests don't exercise. Keep the
   status-code check in one helper and avoid a hierarchy of error types.
4. Closeout per [WORK_CLOSEOUT.md](../context/WORK_CLOSEOUT.md).

## Execution Log

- 2026-12-14: Opened after a Dependabot PR build's contribution step ran
  `coupling party list` with an empty secret and printed the 401 as a
  coroutines stack trace.
- 2026-12-14: Maintainer decision: commands that require a login exit
  non-zero when no token is available; commands that don't require one keep
  exiting 0. This follows the existing `withSdk` boundary.
