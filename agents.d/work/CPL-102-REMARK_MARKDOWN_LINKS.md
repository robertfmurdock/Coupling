# CPL-102 — Check Markdown links with an npm-distributed checker

**Work card protocol: 3**

## Goal and Constraints

Keep the [CPL-98](../work_completed/CPL-98-CHECK_MARKDOWN_LINKS.md) gate:
`./gradlew check` fails on missing local link and image targets and on broken
same-file and cross-file heading anchors in tracked Markdown, offline. External
URL health stays out of scope.

Lychee is published only as GitHub release archives. `versionCatalogUpdate`
cannot list versions from that source, so the pinned version and its four
archive checksums need manual updates. Replace it with `remark-cli` and
`remark-validate-links`, declared in the js-dependencies platform, so
`ncuUpgrade` and Dependabot's npm updates keep the checker current. Remove
Lychee and its Gradle wiring in the same slice.

## Feature Flow

Developers and CI run `./gradlew check`, which reaches `checkMarkdownLinks`.
The task lists tracked Markdown with Git and runs `remark` from the installed
node modules with the link-validation plugin. The plugin resolves targets from
the repository root and skips the app's `/graphiql` route. Warnings fail the
task through `--frail`.

## Time

- **Initial estimate (2026-12-09):** 2 hours. Scope: one Gradle project owning
  the npm tool, a rewritten link task, Lychee removal, docs, and failure probes.
  Comparable: CPL-98 introduced the Lychee task. The largest uncertainty is
  differences in what the two checkers accept on the existing Markdown.
- **Work started:** 2026-12-09 around 09:45 -05:00, after a scratch trial of the
  checker against the repository.

## Execution Log

- A scratch trial of `remark-validate-links` 13.1.0 found that repository
  detection checks pinned GitHub blob URLs against the current tree, flagging
  a historical CPL-72 link. Disabling detection also dropped GitHub `#L` line
  anchors. Passing `repository: false` with a host-less `urlConfig` that allows
  line anchors matches the Lychee scope; the repaired tree then passes. Probes
  for a missing file, same-file anchor, cross-file anchor, and image each
  reported a diagnostic and exited nonzero.
