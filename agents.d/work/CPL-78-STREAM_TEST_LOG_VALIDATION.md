# CPL-78 — Validate large test logs with bounded memory

**Work card protocol: 2**

## Goal and constraints

Make `validateTestJsonl` process accumulated JSONL logs efficiently without a
whole-file size cap imposed by JVM strings or heap capacity. Read records
incrementally and retain only the state needed for validation and the requested
report. Preserve existing command options, report fields, line numbering and
exit behavior. Do not require log resets, larger heaps or truncation to validate
an otherwise supported file.

This concerns total file size; an individual record and requested diagnostic
output still require finite memory. Identify and document those limits rather
than claiming unlimited input. Keep the existing Gradle task and CLI entry point.
Changes to analysis, reconciliation or history validation belong here only where
shared code must change to preserve their existing contracts.

## Feature flow

- **Gradle `validateTestJsonl` → CLI `validate` → `TestLogTools.runValidate`.**
  Open the existing log and consume JSONL records incrementally, preserving
  filtering, schema/command checks and physical line numbers.
- **Record validation → counters and bounded diagnostics → existing report.**
  Count every applicable violation while retaining only the diagnostics needed
  by the requested output. Ordinary validation must not accumulate all input
  records or every violation in memory.
- **Completion → existing CLI result → Gradle gate.** Return the same success or
  failure result and report contract. Close the reader on completion or failure.

## Acceptance evidence

- Existing validation parity scenarios preserve strict/compatibility behavior,
  run filtering, blank lines, malformed records, newline handling, report fields,
  offender limits and exit codes. Add focused cases only for uncovered behavior.
- A generated large-file check through the existing validator succeeds with a
  deliberately constrained JVM heap, proving processing does not require memory
  proportional to total input size. Exercise a late invalid record to prove the
  complete input is visited and diagnostics retain accurate line numbers.
- Check invalid-heavy input as well as valid input: diagnostic retention must
  respect `maxOffenders` while aggregate counts remain accurate. Inspect count
  and line-number types for overflow on large record counts.
- Record a bounded local comparison of input size, elapsed time and peak memory
  using existing tools. Prefer a reproducible generated fixture over retaining
  a gigabyte log or adding a permanent benchmark harness. Select sizes and heap
  limits during implementation so the evidence is meaningful and practical for
  routine delivery; no maintainer access or external observation is expected.

## Plan

1. Read the validation/parity tests and trace retained state in ordinary and
   history modes. Define the streaming contract and reproduce the memory problem
   with a bounded test at the validator/CLI boundary using Testmints guidance.
2. Stream ordinary validation, remove unnecessary violation accumulation, and
   retain bounded diagnostic output. Preserve shared callers' behavior and
   verify the actual Gradle task still invokes the same validation contract.
3. Review counters, resource lifetime and malformed-input behavior; collect the
   bounded memory/time evidence and complete the normal full-check/closeout gate.

## Execution Log

- During CPL-77 closeout, `validateTestJsonl` failed after the test tasks completed
  because `File.readText()` attempted to build a JVM string beyond the maximum
  array length from an approximately 1 GB accumulated log. The existing log-reset
  option allowed that delivery check to finish, but does not resolve validator
  scalability. See [CPL-77](../work_completed/CPL-77-COUPLING_TRANSPORT_CRYPTOGRAPHY.md).
- `TestLogTools.runValidate` currently reads and splits the entire file and
  collects a `RunViolation` for each violation even in ordinary validation,
  where reconciliation does not use the collection. Streaming file reads alone
  would therefore leave invalid-heavy logs with unbounded retained state.
  Relevant owners: `libraries/test-log-analysis/.../TestLogTools.kt` and
  `cli/test-log-tools/.../ValidateCommand.kt`; existing evidence includes
  `ValidateCommandParityTest` and `TestLogReconciliationTest`.
