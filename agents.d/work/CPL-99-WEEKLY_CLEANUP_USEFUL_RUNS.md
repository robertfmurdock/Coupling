# CPL-99 — Make weekly cleanup runs produce real cleanups

**Work card protocol: 3**

## Goal and Constraints

The weekly cleanup workflow has opened no code-changing pull request since it
started. From late July to late November 2026 nearly every run failed at the
baseline `./gradlew check`. Runs that reached the agent spent their turns on
zero-import candidates, and every one was `verified-in-use`. Each pull request
the workflow opened contained only its own history and log files.

Make each run either propose a real cleanup or end without spending agent tokens.

- The full `./gradlew check` stays mandatory for the baseline and for every
  validation. Do not narrow it.
- Agent spend stays small: skip the agent when the run has no deterministic
  candidates, and cap turns.
- Keep CI build-environment setup in one place shared by `main.yml` and the
  weekly workflow so they cannot drift again.

## Findings

- The weekly job lacked environment that `main.yml` provides: the
  `*.localhost` hosts entries, `HOME`, `AUTH0_CLIENT_SECRET`,
  `COUPLING_E2E_TEST_PASSWORD`, `COUPLING_IN_MEMORY` and the S3 build cache.
  Its e2e tests could not log in, and without the remote cache its baseline
  took about 15 minutes.
- Pushes to the S3 build cache are enabled whenever `GITHUB_REF` is master.
  Scheduled weekly runs are on master but assume the read-only
  `LocalDevelopment` role, so whether to push must be declared explicitly.
- `hasNoImportReferences` searched for `import <FileName>`. Kotlin files in the
  same package need no import, and extension functions are imported by their
  function name, not the file name, so the search never identified dead code.
- The focus and strategy rotations were both indexed by `week % 6`. Each focus
  area always got the same strategy, and `libraries/repository/core`, which
  has no tests, always got test-grooming.
- Kotlin compiler warnings are errors in every convention plugin, so a warning
  source finds mostly Gradle deprecations, Apollo, and webpack warnings.
  Generated sources are excluded. The six Apollo unused-fragment warnings come
  from `cli` and `e2e` using a subset of the fragments that `sdk` owns.

## Feature Flow

```
schedule / workflow_dispatch
  └─ setup-coupling-build (composite action, shared with main.yml)
  └─ weeklyCleanupPlan            focus + strategy (independent rotations)
  └─ weeklyCleanupRestoreLedger   ledger branch → build/weekly-cleanup/ledger
  └─ ./gradlew check --warning-mode all  → baseline-build.log   (mandatory)
  └─ weeklyCleanupCandidates      strategy-specific deterministic candidates
       dead-code: files whose top-level declarations are unreferenced elsewhere
       build-warnings: warnings parsed from baseline-build.log
       → candidates.md + candidates.env (AGENT_REQUIRED)
  └─ AGENT_REQUIRED=true → Claude Code (Sonnet, capped turns) edits the tree
  └─ weeklyCleanupEvaluate        code diff only → gates → PR
  └─ weeklyCleanupPublishLedger   verdicts + agent log → ledger branch
```

The ledger (verdict history and agent logs) lives on the
`weekly-cleanup-ledger` branch so runs without code changes open no pull
request yet still remember settled candidates.

## Acceptance Evidence

- Unit tests for rotation independence, the symbol-reference candidate finder,
  the build-warning parser and the agent gate.
- A `workflow_dispatch` run on master after merge passes the baseline, and
  either opens a pull request with a code change or skips the agent and
  publishes the ledger. This needs a maintainer to dispatch the workflow after
  the change lands.

## Plan

1. Closeout review, then archive the card.

## Execution Log

- 2026-12-08: Card opened after reviewing workflow history (see Findings).
- 2026-12-08: Slice 1 — `main.yml` and the weekly job share
  `.github/actions/setup-coupling-build`, which owns hosts, JDK, Gradle, Node,
  Caddy, Docker user IDs, the test secrets and remote build-cache settings.
  `GRADLE_BUILD_CACHE_PUSH` replaces the `GITHUB_REF` check for cache pushes.
- 2026-12-08: Slice 2 — the strategy index is `week / 6`, so each six-week
  block applies one strategy to every focus area.
- 2026-12-08: Slice 3 — verdicts and agent logs move to the
  `weekly-cleanup-ledger` branch. It starts empty: the old zero-import
  verdicts do not apply to the symbol-based finder, and they remain in git
  history. `tcr-delete.sh` now requires `CLEANUP_HISTORY_FILE`.
- 2026-12-08: Slice 4 — dead-code candidates are files whose non-private
  top-level declaration names occur in no other Kotlin source. Run against
  every focus area on this revision, the finder lists nothing. Its one initial
  hit, `e2e/.../visual/CaptureFixture.kt`, is a `@Test` class without a `Test`
  suffix, so files containing `@Test` are now excluded too.
- 2026-12-08: Work moved to its own worktree after a concurrent CPL-93
  session committed onto this branch in the shared checkout; the CPL-99
  commits were cherry-picked onto a fresh branch from master.
- 2026-12-08: Slice 5 — `build-warnings` strategy. The baseline
  `./gradlew check --warning-mode all` output is teed to
  `build/weekly-cleanup/baseline-build.log` and parsed into id-keyed
  candidates. A fresh local baseline lists the six Apollo unused-fragment
  warnings and one webpack `express/lib/view.js` warning. The strategy
  rotation drops the triple dead-code weighting, because the reference-based
  finder currently lists nothing.
- 2026-12-08: Slice 6 — `weeklyCleanupCandidates` writes `candidates.env`
  (`CANDIDATE_COUNT`, `AGENT_REQUIRED`); the CLI install and agent steps run
  only when it is true. Locally, dead-code for `sdk` gates off (0 candidates)
  while build-warnings (7) and boundary-check gate on.
- 2026-12-08: Slice 7 — the agent runs on `us.anthropic.claude-sonnet-5-5`
  (confirmed active in the account's Bedrock inference profiles) with a
  40-turn cap. Haiku runs cost about $0.07 and only executed the TCR script.
  Whether `LocalDevelopment` may invoke the Sonnet profile is unverified until
  the dispatch run.
- 2026-12-08: Removed `.github/weekly-cleanup/agent-prompt.md`, an unused
  copy of the prompt template that still pointed at the retired in-repo
  history. Its last use was the README file list.
- 2026-12-08: Acceptance dispatch 1 ([run 48107514767](https://github.com/robertfmurdock/Coupling/actions/runs/48107514767),
  `dead-code` on `sdk`) passed the baseline on CI, published the ledger and
  reached Sonnet through `LocalDevelopment` (9 turns, $0.13). It opened
  [#3512](https://github.com/robertfmurdock/Coupling/pull/3512), a
  test-grooming deletion in `server/actionz`, so the overrides were lost.
  Defect: the prompt, candidate, log-entry and ledger-publish tasks depended
  on `weeklyCleanupPlan`, and later workflow steps invoked them without the
  override properties, so the plan was re-derived from the rotation. It
  predates this card. It escaped because no check ran two plan-consuming
  invocations in sequence. `WeeklyCleanupPlanOverrideTest` now does, and
  those tasks read the plan file instead of re-deriving it.
- 2026-12-08: Decision — the cleanup pull request's own `Build` check owns
  validation of the agent's change. The workflow does not run a post-agent
  `./gradlew check`, and the PR body and run summary no longer claim one.
- 2026-12-08: Acceptance dispatch 2 ([run 48112859248](https://github.com/robertfmurdock/Coupling/actions/runs/48112859248),
  `dead-code` on `sdk`) kept its overrides, found 0 candidates and skipped the
  agent, gates and pull request. Dispatch 3 ([run 48115386190](https://github.com/robertfmurdock/Coupling/actions/runs/48115386190),
  `build-warnings`) also found 0. With slice 1's remote build cache, the
  Apollo and webpack tasks restored from cache and printed no warnings, and
  reused configuration would hide Gradle deprecations the same way. The weekly
  baseline now runs without either cache. Runner minutes are free on this
  public repository.
- 2026-12-08: Acceptance dispatch 4 ([run 48117412380](https://github.com/robertfmurdock/Coupling/actions/runs/48117412380),
  `build-warnings`). The uncached baseline took 14 minutes and produced the
  same 7 warning ids as the local run. The agent ran on Sonnet (5 turns,
  $0.08) and recorded `skipped` for three Apollo unused-fragment warnings,
  because `cli` and `e2e` use a subset of the fragments `sdk` owns. With no
  code change, it opened no pull request, and the verdicts were published to
  the ledger. Across dispatches 1, 2 and 4, every path ran on CI: baseline,
  agent skipped, agent ran with no change, and agent ran with a pull request
  ([#3512](https://github.com/robertfmurdock/Coupling/pull/3512)).
- 2026-12-08: Maintainer decision on [#3512](https://github.com/robertfmurdock/Coupling/pull/3512):
  keep the fast `PartyContributorQueryTest`. The test-grooming strategy told
  the agent to delete a lower-level test whenever a higher-level test covered
  it, which runs against `TESTING.md`'s overlap rule (consolidate broader
  checks). The strategy now trims redundant higher-level cases instead, and
  `TESTING.md` states the overlap rule for existing tests too. The agent's PR
  summary also claimed a `./gradlew check` it never ran, so the prompt now
  requires reporting only commands that were run.
- 2026-12-08: Whole-change review fixes: ledger publishing retries after a
  failed push and the workflow serializes runs; secrets are exported in
  delimiter form and redacted from the agent stream; warning ids ignore
  source positions; root-level generated warnings are filtered; the
  candidates task reads the history path from the plan; and the override
  test asserts what the candidates step produced.
