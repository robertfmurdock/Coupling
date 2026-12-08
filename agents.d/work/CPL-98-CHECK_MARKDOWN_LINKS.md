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

Today, developers and CI run `./gradlew check` to verify the repository.
After this slice, root `check` depends on `checkMarkdownLinks`, which can also
run on its own. The task supplies the Markdown inputs and repository root to a
pinned Lychee release. Lychee resolves local targets and reports broken links
with their source locations. A nonzero exit fails the Gradle task.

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

## Plan

1. Run a pinned stable Lychee release against the tracked Markdown to establish
   the baseline. Confirm GitHub-style heading resolution against representative
   repository links and classify any intentional exceptions before changing docs.
2. Repair the baseline and enable `checkMarkdownLinks` under root `check` in the
   same releasable slice. Keep tool provisioning reproducible on local and CI
   platforms. Follow the [Gradle playbook](../context/GRADLE_PLAYBOOK.md),
   verify the acceptance cases, and record consequential findings here.

## Execution Log

- Chose offline validation so local paths and anchors can gate the regular build
  without depending on external sites. The broken-link baseline is pending.
