# CPL-123 — Report CLI authentication failures as a clear error

**Work card protocol: 4**

## Time

Started around 12:20 and completed on local master around 12:24 EST on
2026-12-21 (session clock, checks and Git history). About four minutes
elapsed and three to four focused. Both targets exposed the same Apollo
cause and warm Gradle caches kept verification short.

**Initial estimate (2026-12-14; low confidence): 4 hours.** Covers one
common-code change to how party commands surface SDK failures, a blank-token
check, and CLI tests on both platforms. Assumes Apollo's HTTP failure exposes
the status code without platform-specific unwrapping. Largest uncertainty is
whether JS and JVM present the exception identically through
`dataAssertNoErrors`. No comparable completed card exists for CLI error
handling, so this is not calibrated.

## Outcome

Party commands exit 1 with a login remedy when credentials are absent or
the API rejects them. A blank environment token no longer hides a stored
login. The original CI incident escaped because CLI tests covered errors
already expressed as Clikt errors. An Apollo failure escaped into coroutine
machinery on JS.

## Feature Flow and Closeout Review

Both flag states use the same CLI behavior under the maintainer decision
below. No web UI changed.

1. [Main.kt](../../cli/src/commonMain/kotlin/com/zegreatrob/coupling/cli/Main.kt)
   supplies the same token lookup to the root and SDK provider. It prefers
   a nonblank environment value, then a nonblank stored token.
   [CouplingCli](../../cli/src/commonMain/kotlin/com/zegreatrob/coupling/cli/CouplingCli.kt)
   defers signed-out messaging for party commands to SDK loading.
2. [PartyList](../../cli/src/commonMain/kotlin/com/zegreatrob/coupling/cli/party/PartyList.kt)
   uses [withSdk](../../cli/src/commonMain/kotlin/com/zegreatrob/coupling/cli/WithSdk.kt)
   like other party commands. Missing credentials fail before dispatch.
   Queries and contribution saves use Apollo’s `dataAssertNoErrors`.
   After action logging rethrows, the new status check finds the HTTP
   cause and converts only 401 to a Clikt error.
3. [PartyListCLITest](../../cli/src/commonTest/kotlin/com/zegreatrob/coupling/cli/party/PartyListCLITest.kt)
   checks status 1 and the entire message in `missingLoginFails` and
   `rejectedAccessTokenExplainsHowToLogInAgain`. The latter uses a test
   cannon with a real Apollo response. `serverErrorPropagates` checks
   the original 500 cause.
   [CouplingCliTest](../../cli/src/commonTest/kotlin/com/zegreatrob/coupling/cli/CouplingCliTest.kt)
   checks whitespace with no stored login, empty input with a stored login,
   and status 0 with the standalone root’s login guidance.

The whole-change architecture, style and TestMints reviews found no further
changes. Tests exercise Clikt on JS and JVM with controlled credentials.
They omit OS credential stores, live HTTP and the optional production probe.

## Execution Log

- 2026-12-14: Opened after a Dependabot PR build's contribution step ran
  `coupling party list` with an empty secret and printed the 401 as a
  coroutines stack trace.
- 2026-12-14: Maintainer decision: commands that require a login exit
  non-zero when no token is available; commands that don't require one keep
  exiting 0. This follows the existing `withSdk` boundary.
- 2026-12-21: Blank environment values now fall back to stored credentials.
  Without a usable token, SDK loading reports the login remedy once and
  exits 1. The root keeps its informational output outside party commands.
  The original root test covered only version output, so a separate test
  exercises its signed-out behavior.
- 2026-12-21: Apollo wraps the HTTP exception in `dataAssertNoErrors`.
  Both targets reproduced the escaping wrapper. `withSdk` now translates
  a 401 into a Clikt error with both remedies. Logging stays in the action
  pipe. A 500 still propagates with the original HTTP cause.

## Retro

The most useful check was letting Apollo construct its own exception.
A hand-thrown 401 would have skipped the wrapper that made the original
failure hard to diagnose. The CLI now gives one remedy even though the
root and SDK both read credentials to allow for token refresh. The action
logger can still emit a separate diagnostic, as intended.
