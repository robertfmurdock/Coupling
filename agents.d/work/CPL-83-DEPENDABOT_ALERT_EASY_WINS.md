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

## Plan

1. **Refresh range-compatible transitive versions.** Delete the yarn.lock
   entries for the alerted packages, run `./gradlew kotlinUpgradeYarnLock`, and
   check that only the intended entries (and their own dependencies) changed.
   Fall back to a full lock regeneration only if the targeted delete leaves
   too many alerts and the diff stays reviewable. Expected to clear most
   alerts, including all three criticals.
2. **Bump direct parents that pin stale versions.** For alerts that survive
   slice 1 because a direct dependency pins an old range (likely
   `chromedriver`, driver/wdio packages, `@graphql-codegen/cli`), take the
   newest patch/minor release that pulls a fixed version. Skip anything that
   needs a major bump and list it under follow-ups.
3. **Targeted resolutions for leftover high/critical alerts.** Where a parent
   pins an exact vulnerable version and no compatible parent release exists,
   add a yarn resolution through the Kotlin `YarnRootExtension` in the root
   build. Only do this when the forced version is semver-compatible with what
   the parent asks for. Record each resolution and why it is there so it can
   be removed when the parent catches up.
4. **Decision: keep fixes from going stale.** Bring the finding about
   `kotlinUpgradeYarnLock` keeping existing entries to the maintainer, along
   with the smallest option (for example, a periodic targeted re-resolve in
   the existing `Dependency Update` workflow). Implement it only if approved;
   otherwise record the decision.
5. **Decision: residual alerts.** Present the remaining alerts (no fix
   available, major-only fixes, dev-tooling-only exposure) for maintainer
   disposition: leave open, dismiss with reason, or open a follow-up card.
   Dismissing alerts requires maintainer approval.

Side observation, not in scope: the npm entry in `.github/dependabot.yml`
sets `directory` to a `package.json` file path rather than a directory, and
no `package.json` sits beside `kotlin-js-store/yarn.lock`. Mention this in
the slice 4 discussion if it affects Dependabot's ability to open security
PRs. Otherwise leave it alone.

## Execution Log

- 2026-12-04 — Card opened with the alert snapshot and lock-staleness
  finding above.
