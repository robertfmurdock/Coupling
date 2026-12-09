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

## Outcome

Root `check` gates on local Markdown links through `remark-validate-links`,
whose versions follow the js-dependencies `package.json` and its npm update
tooling. See [Markdown link verification](../context/GRADLE_PLAYBOOK.md#markdown-link-verification).
Remove the root `unified-engine` resolution once `remark-cli` and
`remark-validate-links` accept `unified-engine` 12.

## Time

- **Initial estimate (2026-12-09):** 2 hours. Scope: one Gradle project owning
  the npm tool, a rewritten link task, Lychee removal, docs, and failure probes.
  Comparable: CPL-98 introduced the Lychee task. The largest uncertainty is
  differences in what the two checkers accept on the existing Markdown.
- **Work started:** 2026-12-09 around 09:45 -05:00, after a scratch trial of the
  checker against the repository.
- **Actual:** started around 09:45 and pushed to `master` around 10:32 -05:00
  on 2026-12-09: about 50 min elapsed and roughly 35 min focused, from the
  session and local Git history. Two full `check` runs (one failed by heap
  exhaustion, one passing in about 14 min) account for most of the rest. The
  2-hour estimate was high; the checker configuration settled in the first
  scratch trial.

## Execution Log

- A scratch trial of `remark-validate-links` 13.1.0 found that repository
  detection checks pinned GitHub blob URLs against the current tree, flagging
  a historical CPL-72 link. Disabling detection also dropped GitHub `#L` line
  anchors. Passing `repository: false` with a host-less `urlConfig` that allows
  line anchors matches the Lychee scope; the repaired tree then passes. Probes
  for a missing file, same-file anchor, cross-file anchor, and image each
  reported a diagnostic and exited nonzero.
- `scripts:markdown-links` now owns `checkMarkdownLinks`, following the
  `deploy:dashboard` pattern for npm CLIs. Root `check` reaches it through the
  subproject `check`. The task writes the plugin settings to a generated rc
  file because the plugin resolves from the working directory when named.
  Temporary README edits each failed the Gradle task with a diagnostic.
- Lychee's last use was this task. The slice removes its catalog version,
  GitHub release repository, platform mapping, archive checksums, and docs.
  A repository search outside archived cards finds no remaining references.
- `npm audit` reported nine moderate advisories in the glob 10 and minimatch 9
  copies under `unified-engine` 11, which both remark packages still require.
  The checker is build-only and passes Git-listed paths without globs, so none
  was reachable. The root build forces the declared `unified-engine` 12, which
  drops glob, reusing the `ws` resolution mechanism. The repaired tree passes
  and the README probes still fail with diagnostics. The lockfile's remaining
  vulnerable minimatch copies predate this card: 9.x under `karma-webpack` and
  10.x under mocha and `graphql-config`. One name-wide resolution cannot fix
  them because minimatch 3 and 5 consumers expect a different export; the owner
  chose not to pursue per-parent pins.
- The slice first ran in a separate Git worktree. Its plugin and lockfile
  changes missed the build cache, and the full rebuild ran out of heap in the
  e2e JS compile. The work moved to the main checkout, and `AGENTS.md` now
  directs agents to work there unless the owner asks otherwise.

## Closeout Review

- **Trigger.** Developers, the [main workflow](../../.github/workflows/main.yml)
  and the [weekly cleanup workflow](../../.github/workflows/weekly-cleanup-pr.yml)
  run root `check`, which reaches `:scripts:markdown-links:check`. The passing
  full `check` ran the link task.
- **Build task.** The [markdown-links build](../../scripts/markdown-links/build.gradle.kts)
  declares the npm tools through `npmConstrained`, waits for `:kotlinNpmInstall`,
  and passes the repository root, Node executable and shared node modules to
  [CheckMarkdownLinks](../../coupling-plugins/src/main/kotlin/com/zegreatrob/coupling/plugins/docs/CheckMarkdownLinks.kt).
  The [root build](../../build.gradle.kts) forces the declared `ws` and
  `unified-engine` versions through `forceDeclaredVersion`.
- **Verification.** Git supplies the tracked Markdown paths. The task writes an
  rc file with the plugin settings and runs `remark` with `--frail`. The README
  probes showed a missing file, same-file heading, cross-file heading and image
  each fail the Gradle task with a diagnostic; the repaired tree passes.
- **Whole-change pass.** `$gradle-best-practices` on the diff reported that
  `dependsOn(":kotlinNpmInstall")` orders the task with a literal name rather
  than wiring the installed modules as an input. The line follows the existing
  npm CLI pattern in `deploy:dashboard` and `libraries:json`; wiring the root
  install output would add cross-project task access, so it stays. No other
  catalog entry applied to the diff. No tests changed: this is build wiring,
  verified by the probes and the full `check`.
