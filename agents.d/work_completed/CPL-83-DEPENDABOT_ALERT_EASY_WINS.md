# CPL-83 — Reduce open Dependabot alerts through low-risk lock refreshes

**Work card protocol: 2**

## Goal and Constraints

Reduce the number of open GitHub Dependabot alerts with cheap, low-risk changes.
Favor easy wins over completeness: lock refreshes within already-declared
ranges, patch/minor bumps of direct dependencies, and narrowly scoped yarn
resolutions. Major-version upgrades, dependency replacement, and build or
tooling overhauls are out of scope; record any such candidate as a follow-up
instead of pursuing it here.

Preserve existing behavior. Each slice is a dependency-only change gated by
`./gradlew check`; no new tests are expected unless a bump changes behavior.

### Starting point (2026-12-04)

- 141 open alerts: 3 critical, 73 high, 53 medium, 12 low.
- Every alert is an npm package in `kotlin-js-store/yarn.lock`, and all are
  transitive (a few are reported as inconclusive).
- Most have a patched version that the declared range already allows. For
  example, `brace-expansion@^1.1.7` is locked at 1.1.14 (fix: 1.1.21),
  `axios@^1.19.0` at 1.19.0 (fix: 1.20.0), `undici@^7.25.0` at 7.29.0
  (fix: 7.30.1), `fast-uri@^3.0.1` at 3.1.2 (fix: 3.1.9), and
  `ip-address@^10.1.1` at 10.2.0 (fix: 10.7.4).
- The daily `Dependency Update` workflow runs `kotlinUpgradeYarnLock` and its
  PRs merge, but existing lock entries are kept. Transitive versions only
  move when a parent changes, which is why fixable alerts pile up.
- Critical: `cross-spawn` (via `create-wdio`), `proxy-addr` (via `express`),
  `shell-quote` (via `@graphql-codegen/cli`). All three have patched versions.
- Many high-volume alerts come from dev and test tooling (`chromedriver` pulls
  `axios` and `adm-zip`; webdriver, gecko/edge drivers, `jsdom`, and
  `serverless` pull `undici`). One `adm-zip` advisory has no patched release.

## Feature Flow

```
libraries/js-dependencies/package.json  (direct npm declarations)
        │  + Kotlin/JS module npm() deps
        ▼
Kotlin Gradle plugin yarn install  ──reads/writes──▶  kotlin-js-store/yarn.lock
        │                                               (kotlinStoreYarnLock /
        │                                                kotlinUpgradeYarnLock)
        ▼
GitHub dependency graph scans yarn.lock ──▶ Dependabot alerts (open count)
```

This card changes only the lock and, where needed, direct version
declarations or yarn resolutions. The observable outcome is a lower open
alert count once `master` is pushed and GitHub rescans the lock.

## Acceptance Evidence

- Open alert count by severity, before and after, from
  `gh api 'repos/{owner}/{repo}/dependabot/alerts?state=open' --paginate`.
  Record it in the Execution Log after each pushed slice. GitHub rescans after
  a push, so count on `master`.
- `./gradlew check` passes for each slice, then the normal CI build and
  deployment succeed with the site live. Together these show the refreshed
  dependencies still build, test, and run.
- Gap: alert counts don't prove that unexercised paths in tooling-only
  packages still work. CI covering the tooling that uses them (e2e drivers,
  codegen, Serverless packaging) is the accepted proxy.

## Outcome

Open Dependabot alerts fell from 141 (3 critical, 73 high, 53 medium, 12 low)
to 3 medium. The Build + Release run for the pushed slices succeeded and the
site responded 200 afterwards.

- `kotlin-js-store/yarn.lock` was re-resolved within the declared ranges.
- A root `ws` resolution, versioned from `libraries/js-dependencies/package.json`,
  overrides Ktor's exact `ws@8.20.1` pin. Remove it once Ktor's pin reaches a
  fixed release.
- `rootPackageJson` now declares yarn resolutions as an input.
- The daily `Dependency Update` workflow runs `refreshYarnLock`, so
  range-compatible fixes are picked up without manual lock surgery. Its first
  scheduled run after this change had not yet been observed at closeout. A
  failure would surface as a failed workflow run or a red update PR.

Remaining by decision: `glob`/`minimatch` medium alerts held by mocha,
karma-webpack and graphql-config stay open until those packages move to
fixed lines. The daily refresh will pick that up.

Not pursued: the npm entry in `.github/dependabot.yml` points `directory`
at a file path. It did not block this work.

## Execution Log

- 2026-12-04 — Card opened with the alert snapshot and lock-staleness
  finding above.
- 2026-12-04 — Lock refresh landed. Deleting the lock entries for the 32
  alerted package names, plus in-range parents that pinned old children
  (`proxy-agent` chain, `socket.io-adapter`, `@graphql-tools/url-loader`), and
  re-running `kotlinUpgradeYarnLock` leaves 5 of the 141 alerts with a locked
  version still in a vulnerable range (2 high `ws`, 3 medium `glob`/`minimatch`),
  by local semver check. No criticals remain. GitHub's count is pending a push.
- 2026-12-04 — Parent bumps (old slice 2) are a no-op: Ktor 3.6.2, mocha
  12.0.3, karma-webpack 5.0.1 and graphql-config 6.0.0 are already the latest
  releases and still pin the vulnerable lines.
- 2026-12-04 — `ws` resolution landed in the root build
  (`YarnRootExtension.resolution("ws", "^8.23.0")`), replacing Ktor's exact
  `ws@8.20.1` pin. The local semver check leaves 3 medium alerts (`glob`/
  `minimatch`) and no high or critical. Gotcha: `rootPackageJson` does not
  treat resolutions as an input, so after a resolution change, run it with
  `--rerun` (or from `clean`, as CI and the `Dependency Update` workflow do).
- 2026-12-04 — The root build now declares the yarn resolutions
  (`YarnRootEnvSpec.resolutions`) as an input of `rootPackageJson`, which
  closes the gotcha above. Changing or reverting a resolution reruns the
  task; an unchanged one stays UP-TO-DATE with the configuration cache on.
- 2026-12-04 — The `ws` resolution now reads its version from
  `libraries/js-dependencies/package.json` (currently `^8.23.1`) rather than a
  literal in the root build. ncu and Dependabot updates to that declaration
  carry through to the forced version, and the edit invalidates
  `rootPackageJson`.
- 2026-12-04 — Pushed to `master`. GitHub now reports 3 open alerts (all
  medium: `glob`, `minimatch` ×2), down from 141.
- 2026-12-04 — Maintainer decisions. Residual `glob`/`minimatch` alerts stay
  open until mocha, karma-webpack and graphql-config move to fixed lines.
  To keep fixes from going stale, the daily `Dependency Update` workflow now
  runs a new root `refreshYarnLock` task in place of `kotlinUpgradeYarnLock`.
  The task deletes the stored and working locks and re-resolves every npm
  dependency within its declared range. A full refresh was chosen over a
  refresh targeted at alerted packages because the workflow token can't read
  Dependabot alerts. Local dry run: `./gradlew refreshYarnLock`.
- 2026-12-04 — Closeout review: the `ws` resolution now fails with a clear
  error if `libraries/js-dependencies/package.json` stops declaring `ws`. In
  practice `npmConstrained("ws")` in `server/local-express` fails first today.
  Card archived.
