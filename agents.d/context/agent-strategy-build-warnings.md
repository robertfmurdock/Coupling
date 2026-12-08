### Build-Warning Cleanup
The workflow ran the mandatory `./gradlew check --warning-mode all` without the
build or configuration cache before this session and parsed its warnings into `__CANDIDATES_FILE__`. Each entry has a
stable id (`warning-xxxxxxxx`) followed by the warning text. Warnings in
generated sources are already omitted, and ids with a recent verdict in the
history are filtered out.

- Read the candidate list first. The focus area does not limit this strategy;
  a warning may come from any module or from build logic.
- Choose the warning with the clearest behavior-preserving fix: a deprecated
  Gradle API replaced by its documented successor, a deprecated call replaced
  by its replacement, or configuration that removes the cause of a webpack or
  Apollo warning.
- Fix the cause. Do not hide the warning with `@Suppress`, compiler flags or
  log filters, unless you have confirmed it is a false positive; record that
  reasoning in the history.
- Validate with `./gradlew check -q --console=plain 2>&1 | tail -100`. If it
  fails and the fix cannot be completed within the change limits, restore the
  files you edited with `git checkout -- <files>`.
- Record one history line per warning you evaluate, keyed by its id:
  `fixed`, `skipped` (not fixable within this run's scope; give the reason) or
  `queued`.
- Evaluate at most **3** warnings this session. One fixed warning is a
  complete run.
