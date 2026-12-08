# CPL-98 — Fail the regular build on broken local Markdown links

**Work card protocol: 3**

## Goal and Constraints

Catch missing local link and image targets and broken Markdown heading anchors
before changes merge. Root `check` currently has no Markdown link validation.
Use Lychee in offline mode with anchor checking enabled. External URL health
and Markdown style rules are outside this card's scope.

Scan tracked repository Markdown, including READMEs, agent guidance, and work
cards. Resolve relative links from their source file and check anchors in the
same file and across files. Keep any exclusions specific to intentional inputs,
such as test fixtures, and record the reason for each.

## Feature Flow

Developers and CI run `./gradlew check` to verify the repository. Root
`check` depends on `checkMarkdownLinks`, which can also run on its own.
The task supplies the Markdown inputs and repository root to a pinned Lychee
release. Lychee resolves local targets and reports broken links with their
source locations. A nonzero exit fails the Gradle task.

## Acceptance Evidence

- A baseline scan identifies outstanding errors. The final scan passes after
  stale targets and anchors are corrected. Preserve the meaning of historical
  work-card entries when repairing their links.
- With temporary changes to a tracked Markdown file, verify that a missing
  relative target, a missing same-file anchor, and a missing cross-file anchor
  each fail `./gradlew checkMarkdownLinks` with an actionable diagnostic.
  Restore the file and verify the focused task passes.
- Verify that `./gradlew check` includes the link task and passes with the
  repaired docs. Confirm the pinned checker is available through the documented
  local setup and on both the main and weekly cleanup CI paths that run root
  `check`.

## Outcome

The existing local build and CI entry points now gate on local Markdown links.
See [Markdown link verification](../context/GRADLE_PLAYBOOK.md#markdown-link-verification)
for the focused command and supported platforms.

## Execution Log

- Lychee 0.24.2 reported four failures across three documents. Two archived
  cards now link to the historical Git revisions. Two links in
  `ContributionStart.md` target the app's `/graphiql` route. The checker maps
  that root-relative destination to the deployed URL for offline exclusion,
  preserving how both links resolve in the application.
- Gradle resolves the pinned archive for macOS or Linux and verifies its
  checksum before execution. Local and CI builds use the same task and need no
  separate Lychee installation.
- With Gradle's configuration cache reused, temporary edits to the README
  produced separate diagnostics for a missing file, a missing same-file
  heading, and a missing heading in another file. The x86-64 Linux archive
  also scanned the repaired tree in a network-disabled container.

## Closeout Review

- **Trigger.** The existing [main workflow](../../.github/workflows/main.yml)
  and [weekly cleanup workflow](../../.github/workflows/weekly-cleanup-pr.yml)
  invoke the same root `check` entry point as developers. The Gradle task graph
  confirms root `check` reaches the new link check.
- **Build task.** The [root build](../../build.gradle.kts) adds the verification
  task and restricts its artifact repository to Lychee. It passes the
  platform-specific archive and checksum to
  [CheckMarkdownLinks](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/docs/CheckMarkdownLinks.kt).
  The Gradle review confirmed lazy artifact selection and configuration-cache
  reuse. The check runs against the current working tree because deleting or
  renaming a target can break a link without editing its source.
- **Verification.** Git supplies the tracked Markdown paths. The task verifies
  the archive checksum and runs Lychee offline. The README failure probe
  confirmed that Lychee diagnostics reach Gradle and a failed link fails the
  task. The clean scan and Linux probe cover the repaired baseline. CI
  reachability was checked from workflow wiring and the Linux archive probe.
