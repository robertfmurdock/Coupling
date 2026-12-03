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

Complete. `validate` and `validate-history` now read the log one line at a time
and keep only counters and up to `maxOffenders` offenders. History mode still
keeps each violation, because reconciliation groups violations by run. Memory
limits that remain: one record, and the requested offenders, must fit in memory.
Remaining scope, not addressed here: `analyze` and `reconcile` still load the
whole file with `File.readText()`. `reconcile` also runs validation with an
unlimited offender count.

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
- Shipped in one slice. A single streaming JSONL reader replaces `readText` for
  validation, and `splitJsonlLikeNode` delegates to it, so all commands share
  one set of line-splitting rules (LF only, a CR before an LF is dropped, the
  text after the last LF is always a line). Ordinary validation records
  offenders without keeping violations. Counters and line numbers are now
  `Long`; `Int` would overflow past about 2.1 billion lines, which a large log
  of short lines can reach. The JSON report fields are unchanged.
- Coverage: a parity scenario fixes how blank lines, CRLF endings and a
  trailing newline are counted. `ValidateLargeLogTest` validates generated
  logs of about 64 MB in a child JVM limited to `-Xmx32m`, one valid log with a
  late invalid record and one where every record is invalid. Both take about
  1 s each. Before the change, both failed with `OutOfMemoryError` in
  `readText`. A temporary fault that kept every violation in ordinary mode made
  the invalid-heavy scenario fail with `OutOfMemoryError`.
- Local comparison (OpenJDK 22, strict mode, `/usr/bin/time -l`). Real
  accumulated log, 166 MB with 197,046 lines: the old code took 1.3 s with
  1.6 GB peak RSS; the new code took 0.9 s with 0.41 GB at the default heap.
  The reports were identical apart from the file path. Seven concatenated
  copies, 1.16 GB with 1,379,323 lines: the old code failed with
  `OutOfMemoryError: Required array length 2147483638 + 10 is too large`, the
  same failure as in CPL-77. The new code completed in 5.5 s with 0.42 GB RSS
  at the default heap, and in 3.9 s with 0.11 GB RSS at `-Xmx32m`.
