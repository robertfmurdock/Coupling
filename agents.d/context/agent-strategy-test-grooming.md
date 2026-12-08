### Test Grooming Protocol

Evaluate whether tests are placed at the **right architectural level** per the
confidence-anchor philosophy in `TESTING.md`. This strategy
targets redundancy, not dead code: tests execute and pass — the question is
whether they provide the *right kind* of confidence at the *right boundary*.

#### Candidate List

A pre-computed list of test files in the focus area is available at
`__CANDIDATES_FILE__`. Read it first and use it as your starting point.
Pick candidates from this list — do not scan for test files from scratch.

#### Direction of the Ratchet

This applies the overlap rule in `TESTING.md`. Keep the important check at the
highest affected level and handle variations at the cheapest level that can
observe them. Higher-level tests stay coarse:
they prove the wiring and the behavior that only appears through the
integration. Detail moves down; it never moves up.

- **Never delete a lower-level test because a higher-level test also covers
  it.** A fast, focused test that duplicates a slow one is the one to keep.
- A variation stays at the higher level only when it exhibits a problem there
  and nowhere cheaper, such as serialization, wiring, authorization or
  cross-boundary behavior.

#### Discovery Heuristic (apply to each candidate)

1. **What boundary does this test verify?**
   Internal logic, module API, cross-module composition, GraphQL contract, or e2e behavior.

2. **For a higher-level test case:** does a cheaper test already prove the same
   variation, and does another case in the same higher-level test still prove
   the wiring? Cite both by full file path and test name.

3. **For a lower-level test:** is there a variation that only a higher-level
   test covers, which this level could observe? Cite the higher-level case.

#### Written Justification Required Before Any Edit

Before removing a higher-level test case, write:

1. The variation the case checks.
2. The cheaper test that proves the same variation (full path, test name).
3. The remaining higher-level case that still proves the wiring.
4. Why the variation does not depend on the integration to show a problem.

If any of the four cannot be answered concretely, record the verdict below
without editing.

#### Action Paths

- **Redundant higher-level variation (cheaper proof and a remaining wiring
  case both exist):** remove that one higher-level test case and run
  `./gradlew check -q --console=plain 2>&1 | tail -100`. Record
  `test-grooming-push-down`. Restore the case with `git checkout -- <file>` if
  the check fails, and record `test-grooming-revert`.
- **Variation only covered at a higher level but observable lower:** record
  `test-grooming-move-candidate` naming the higher-level case and the target
  test. Do not write the new test in this run.
- **Under-integrated anchor (behavior crosses a boundary, no higher-level test
  exists):** record `test-grooming-gap`.
- **Orphaned variation (its confidence anchor was removed):** record
  `test-grooming-orphan` with the missing anchor noted.
- **Correctly placed:** record `verified-anchor-or-variation`.

#### History Verdicts

Append to `__HISTORY_FILE__` immediately after each verdict:

```
- <TestFile.kt>: test-grooming-push-down — removed <case>; <CheaperTest.kt> <test> covers it, <case> keeps the wiring
- <TestFile.kt>: test-grooming-revert — removal attempted; build failed; case restored
- <TestFile.kt>: test-grooming-move-candidate — <case> could move to <target test or level>
- <TestFile.kt>: test-grooming-gap — no higher-level anchor exists
- <TestFile.kt>: test-grooming-orphan — variation test; its confidence anchor is missing
- <TestFile.kt>: verified-anchor-or-variation — correctly placed; retain
```

#### False-Positive Guards

- "Nothing imports it" is **not** a signal of redundancy. Test files are auto-discovered.
- Build passing after deletion is **not** proof of redundancy. It only proves remaining tests pass.
- Same function name ≠ same behavioral intent. A higher-level test calling a function as
  part of a larger flow may not assert the same edge cases as a focused unit test.

#### Scope

- Maximum candidates evaluated **this session**: **3**.
- Remove at most one higher-level test case per run. Never delete a whole test file.
- Do not attempt test moves across `client/` ↔ `server/` boundaries.
- Do not modify test assertions.
