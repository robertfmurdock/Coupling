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

## Plan

1. **Verify the landed workflow.** Confirm that the Autorebase run for the
   landing push succeeds. Then delete the `autorebase:non-rebaseable` label,
   which only the removed action applied. Confirm that later non-`master`
   pushes start no Autorebase runs.
2. **Optional: observe a natural rebase.** The next opted-in automation PR that
   falls behind gets rebased, starts a new `Build`, and auto-merges. This is not
   a closure gate.

## Execution Log

- 2026-12-05 — Card opened from the jsmints cutover. Coupling's Autorebase
  history (last 30 runs) is 28/29 successful on push. The jsmints first run
  passed with no opted-in PRs open.
- 2026-12-07 — Replaced `MoveLab-Studio/AutoRebase@v0.2.0` with the target
  `gh pr update-branch --rebase` workflow, which triggers on `master` pushes
  only. No other `.github/` file referenced the action. No PRs carried either
  autorebase label at the time.
