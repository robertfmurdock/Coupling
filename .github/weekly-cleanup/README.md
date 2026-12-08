# Weekly Cleanup PR Automation

This directory contains policy and operator notes for the scheduled cleanup PR workflow.

## Files
- `agent-prompt-harness.md`: active template rendered with the selected strategy.
- `agent-prompt.md`: standalone prompt reference.
- Shared contribution guidance: [AGENTS.md](../../AGENTS.md); no bootstrap step is needed.

## Ledger
Candidate verdicts (`cleanup-history.md`) and rendered agent logs (`logs/`) live
on the `weekly-cleanup-ledger` branch, not on `master`. Each run checks the
branch out into `build/weekly-cleanup/ledger` with `weeklyCleanupRestoreLedger`
and pushes new verdicts with `weeklyCleanupPublishLedger`, so a run that
changes no code opens no pull request. Read it with
`git fetch origin weekly-cleanup-ledger && git show FETCH_HEAD:cleanup-history.md`.

## Workflow
- Workflow file: `.github/workflows/weekly-cleanup-pr.yml`
- Trigger:
  - Weekly schedule (`0 15 * * 1`)
  - Manual (`workflow_dispatch`)
- Opens a pull request labelled `cleanup` only when the agent changed code
  within the safety gates (`MAX_CHANGED_FILES`, `MAX_CHANGED_LINES` in the
  workflow env).
- The agent runs only when `weeklyCleanupCandidates` writes
  `AGENT_REQUIRED=true` to `build/weekly-cleanup/candidates.env`: list-based
  strategies need at least one candidate; judgment strategies always run.

## Local Dry Run
- `./gradlew :scripts:weekly-cleanup:weeklyCleanupPlan`
- `./gradlew :scripts:weekly-cleanup:weeklyCleanupRestoreLedger`
- `./gradlew :scripts:weekly-cleanup:weeklyCleanupRenderPrompt`
- `BEDROCK_INFERENCE_PROFILE_ID=<profile-id> CLEANUP_HISTORY_FILE=build/weekly-cleanup/ledger/cleanup-history.md ./scripts/weekly-cleanup/run-cleanup.sh`
- `./gradlew :scripts:weekly-cleanup:weeklyCleanupEvaluate`

## Configuration
- Model: `BEDROCK_INFERENCE_PROFILE_ID` in the workflow
  (`us.anthropic.claude-sonnet-5-5`), capped by `WEEKLY_CLEANUP_MAX_TURNS`.
- Runner setup is shared with `main.yml` through
  `.github/actions/setup-coupling-build`.
- AWS auth:
  - Workflow uses GitHub OIDC with `aws-actions/configure-aws-credentials`.
  - Current role in workflow: `arn:aws:iam::174159267544:role/LocalDevelopment`.

## Focus Rotation
1. `client/components`
2. `sdk`
3. `server/actionz`
4. `libraries/model`
5. `libraries/repository/core`
6. `e2e`

The week of the year selects the focus (`week % 6`). The strategy advances
once every six weeks (`week / 6`), so every focus area receives every strategy
over a full cycle. The rotation lives in `WeeklyCleanupPlanTask.kt`.

## Tuning
- To tighten scope, lower the file/line limits in workflow env.
- To change validation depth, update `focus -> Gradle task` mapping.
