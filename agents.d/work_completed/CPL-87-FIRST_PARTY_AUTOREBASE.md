# CPL-87 — Autorebase opted-in PRs with first-party `gh` instead of a third-party action

**Work card protocol: 2**

## Goal and Constraints

Keep opted-in automation PRs current with `master` so auto-merge can complete,
while reducing what Coupling maintains and trusts. `master` requires the `Build`
check with branches up to date (`strict: true`), so an opted-in PR that falls
behind stays blocked until something rebases it.

Today `.github/workflows/autorebase.yml` runs `MoveLab-Studio/AutoRebase@v0.2.0`
with `COUPLING_PAT`. That is a small third-party action holding a write token,
it targets Node.js 20 (runs already log GitHub's Node 20 deprecation warning),
and it runs on every push to every branch. Replace it with a workflow that runs
GitHub's own `gh pr update-branch --rebase`, matching the approach jsmints
adopted in `robertfmurdock/jsmints@c572aebd`.

- Keep the `autorebase:opt-in` label contract. `dependency-update.yml`,
  `update-gradle-wrapper.yml` and `weekly-cleanup-pr.yml` already apply it, and
  hand-authored PRs are not force-pushed unless labeled.
- Keep using `COUPLING_PAT`. Pushes made with `GITHUB_TOKEN` do not start
  workflows, so the rebased branch would never get a new `Build` run.
- Do the minimum: no conflict labels, behind-checks or concurrency handling.
  A failed rebase only logs a warning; the PR stays blocked as it does today.
- Dependabot PRs are out of scope; Dependabot rebases its own branches.

## Feature Flow

```
push to master
  └─ Autorebase workflow (push: master only)
       ├─ gh pr list --label autorebase:opt-in        → open opted-in PR numbers
       └─ for each PR: gh pr update-branch --rebase   (as COUPLING_PAT)
            ├─ behind  → GitHub rebases + force-pushes the head branch
            │             └─ Build runs on the new head → auto-merge completes
            └─ conflict/already current → ::warning:: in the run, PR unchanged
```

A newly labeled PR waits for the next push to `master`. The old `labeled`
trigger is dropped.

Target workflow (as landed in jsmints, with Coupling's secret):

```yaml
name: Autorebase
on:
  push:
    branches:
      - master
jobs:
  auto-rebase:
    name: AutoRebase
    runs-on: ubuntu-latest
    steps:
      - name: Rebase opted-in pull requests
        env:
          # PAT so the rebased branch triggers CI (GITHUB_TOKEN pushes do not).
          GH_TOKEN: ${{ secrets.COUPLING_PAT }}
          GH_REPO: ${{ github.repository }}
        run: |
          for pr in $(gh pr list --label autorebase:opt-in --json number --jq '.[].number'); do
            gh pr update-branch "$pr" --rebase || echo "::warning::Could not rebase #$pr"
          done
```

## Acceptance Evidence

- The Autorebase run for the push that lands this change succeeds and lists the
  opted-in PRs it attempted. This shows the trigger, token and `gh` invocation work.
- The next opted-in automation PR that falls behind `master` is rebased by a
  run, gets a new `Build` run on its new head, and auto-merges. This is the
  outcome the card exists for. It needs elapsed time for a natural occurrence,
  so it is optional verification rather than a closure gate if the first check passes.
- `MoveLab-Studio/AutoRebase` no longer appears in `.github/`, and Actions shows
  no runs on non-`master` pushes after the change.

### Component map

- **Workflow · Autorebase.** CPL-87 replaced
  [`autorebase.yml`](../../.github/workflows/autorebase.yml) in place. It now
  triggers only on pushes to `master`. It lists open PRs labeled
  `autorebase:opt-in` and asks GitHub to rebase each one as `COUPLING_PAT`.
  A failure logs a warning and leaves the PR as it was.
  [Workflow change](https://github.com/robertfmurdock/Coupling/commit/ea00bd094).
- **Label producers, reused.**
  [`dependency-update.yml`](../../.github/workflows/dependency-update.yml#L48),
  [`update-gradle-wrapper.yml`](../../.github/workflows/update-gradle-wrapper.yml#L50) and
  [`weekly-cleanup-pr.yml`](../../.github/workflows/weekly-cleanup-pr.yml#L230)
  still apply `autorebase:opt-in` when they open PRs. They were unchanged.
- **Removed.** The `MoveLab-Studio/AutoRebase@v0.2.0` step was the action's
  only use in `.github/`. The `autorebase:non-rebaseable` repository label,
  which only that action applied, was deleted. The remaining mention is a
  local, untracked `.claude/settings.local.json` permission entry.

## Test walkthrough

This change touches only the workflow, so it has no automated tests. Its
evidence is the Actions run for the push that landed it. That run executed the
new `Rebase opted-in pull requests` step and succeeded. No PRs were opted in,
so it attempted no rebases.

## Outcome

Opted-in automation PRs are rebased by GitHub's own `gh pr update-branch
--rebase`. The workflow runs only on `master` pushes, and Coupling no longer
grants its PAT to a third-party action.

- [Actions run 47906193442](https://github.com/robertfmurdock/Coupling/actions/runs/47906193442)
  for `ea00bd094` succeeded. The trigger, token, and `gh` invocation work.
- `MoveLab-Studio/AutoRebase` no longer appears in `.github/`. After the
  change, the only Autorebase run was the one on `master`. No branch had
  been pushed when the card closed, so the absence of non-`master` runs
  rests on the trigger definition and has not yet been observed.
- Optional and unobserved: the next opted-in PR that falls behind should be
  rebased, start a new `Build`, and auto-merge.

## Execution Log

- 2026-12-05 — Card opened from the jsmints cutover. Coupling's Autorebase
  history (last 30 runs) is 28/29 successful on push. The jsmints first run
  passed with no opted-in PRs open.
- 2026-12-07 — Replaced `MoveLab-Studio/AutoRebase@v0.2.0` with the target
  `gh pr update-branch --rebase` workflow, which triggers on `master` pushes
  only. No other `.github/` file referenced the action. No PRs carried either
  autorebase label at the time.
- 2026-12-07 — The landing Autorebase run succeeded with no opted-in PRs. The
  `autorebase:non-rebaseable` label was deleted after confirming that no open
  issue or PR carried it. Only closed PRs had it. Closed with a proportionate
  closeout review. The workflow has no tests, and no in-scope findings
  remained.
