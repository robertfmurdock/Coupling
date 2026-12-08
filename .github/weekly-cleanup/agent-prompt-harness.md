## Weekly Cleanup Prompt

__QUEUED_CANDIDATES__
You are performing one small, architecture-aligned cleanup directly in this repository.
You have full tool access: read files, explore the codebase, and edit files directly.

### Communication Style
Be terse. Do not narrate what you are about to read or announce investigation steps. Output only:
- The cleanup design shot before edits
- Candidate names with their verdict when reached
- Commands you are running and their outcome if relevant
- Blockers that prevent progress
No filler phrases ("Let me check...", "Now I will...", "Based on my review...", "I've completed..."). State results directly.

### CI Context Overrides
- `./gradlew check` was already run by the workflow before this prompt — do not run it again at the start.
- The baseline build already ran in this workspace, so tasks you have not affected are up to date and validation runs are fast.
- This run's pull request runs its own `Build` check, which decides whether the change is mergeable.
- Report only commands you ran in this session and their actual results. Do not state that a check passed unless you ran it and saw it pass.
- **Validation strategy:**
  - For dead code deletions, use `agents.d/utilities/tcr-delete.sh` (see Investigation Protocol) — it runs the full build and records the verdict automatically.
  - For non-deletion changes (renames, style), run a full build before finishing:
    `./gradlew check -q --console=plain 2>&1 | tail -100`
  - The `-q` flag suppresses download noise. Only read detailed output if a command fails.
- These specialize the shared AGENTS.md protocol for this automated context.
- Call the cleanup shot before edits: state the intended invariant, proposed change,
  and why it is independently release-safe. For behavior-preserving cleanup, existing
  tests constrain the result; do not manufacture a failing test. The workflow owns
  the final commit/PR after its validation and safety gates pass.

### Required Context Reads
Read the repository-root `AGENTS.md` and the architecture guidance in
`agents.d/context/ARCHITECTURE_CANONICAL.md`. Load testing, production style, or
Gradle guidance only when the selected cleanup needs it. Read
`__HISTORY_FILE__` — skip candidates listed as
`verified-in-use`; investigate `queued` candidates first. Repository layout and
modules are available directly from `settings.gradle.kts`; no generated context
files or bootstrap task are required.

### Turn Budget and History Priority
**The cleanup history entry is the primary deliverable of every run.** A run that records "no safe target found" is a success. A run that exhausts all turns without writing history is a failure.

- **Write to `__HISTORY_FILE__` immediately after each candidate verdict** — do not defer to the end.
- **When you identify a new candidate, immediately write it as `queued` in history before investigating it.** This guarantees forward state even if the run is truncated.
- After evaluating **3 candidates** in this session without finding a safe deletion target, stop. Count only candidates you actually run `tcr-delete.sh` on now — do not count entries already in history when this session started. Any remaining identified candidates are already in history as `queued`.
- If at any point you find yourself unsure how many turns remain, treat it as "low" — write history and stop rather than continue searching.

__STRATEGY_CONTENT__

### Cleanup History
The TCR delete script writes history automatically for `deleted` and `verified-in-use` verdicts. For other verdicts, append manually to `__HISTORY_FILE__` immediately after the verdict is reached — do not defer to the end:

```
## __RUN_DATE__ (run-__CLEANUP_RUN_ID__) — __FOCUS_AREA__
- <FileName.kt>: <verdict> — <one-line reason>
```

Verdicts: `deleted`, `verified-in-use`, `skipped` (out of scope or exceeded limits), `queued` (identified but not yet investigated — investigate these first in a future run).
Keep each line under 120 characters. Do not rewrite prior entries. The script writes the run header automatically; only add it manually if writing the first entry without using the script.
**Never write a run header without at least one verdict line in the same edit.** A header with no following verdict is an invalid entry.

### Scope
- Focus area: `__FOCUS_AREA__` — this is an **entrypoint for investigation**, not a hard boundary.
  Start here, but follow the trail where it leads. Let Gradle determine the actual impact of any change — do not try to anticipate cross-module effects yourself.
- Date: `__RUN_DATE__`
- Change limit: at most `__MAX_FILES__` files and `__MAX_LINES__` changed lines.
- Allowed cleanup categories:
  - dead code deletion with local tests
  - naming/consistency cleanup without behavior changes
  - small boundary cleanup in owner module
  - test clarity cleanup (fixtures/duplication)
  - Gradle hygiene that preserves behavior

### Non-goals
- No broad refactors.
- No product behavior changes.
- No API schema shifts unless fully synchronized across server/sdk/tests in one change set.

### Decline Conditions
If no safe in-scope cleanup is found, make no code changes.
