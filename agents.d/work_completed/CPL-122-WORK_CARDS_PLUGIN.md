# CPL-122 — Read Coupling work cards with the Work Cards Gradle plugin

**Work card protocol: 3**

## Goal

Let contributors list estimates, pick an ID and investigate a handoff with
the existing wrapper. Use the [Gradle plugin](https://github.com/robertfmurdock/ze-great-tools/tree/5.3.0/tools/work-cards-plugin)
so the build owns the version and estimate field. Keep Markdown authoritative
and avoid a separate CLI install. Preserve card contents and paths.

## Time

**Initial estimate (2026-12-14):** 1 hour.

Includes discovery, replacing the local report, updating instructions and
checking real cards. Assumes the published plugin resolves alongside Digger.
Build waits and plugin compatibility are the main uncertainties. No close
timing comparison found.

**Started:** 2026-12-14 around 09:57 EST, from the local clock.

**Completed:** 2026-12-14 around 10:04 EST, from the local clock when
7e2b02b68 landed on master. **Elapsed:** about 7 minutes. **Focused:** about
4 minutes including discovery and review, excluding unattended build time.
The published field configuration fit directly and required no adapter.

## Feature Flow

Contributors run root Gradle tasks → the plugin reads agents.d/work and
agents.d/work_completed → the console shows linked titles and latest Time
estimates, a requested section, incoming links or a suggested CPL number.
Authors still edit and move files manually.

## Outcome

Contributors can use the wrapper for the entire read-only workflow. The
[checklist](../context/WORK_CHECKLIST.md#read-a-card) owns the commands.

## Closeout Review

- A contributor looking for a handoff runs `listWorkCards`. The
  [catalog](../../gradle/libs.versions.toml) supplies the plugin version.
  The [root build](../../build.gradle.kts) applies it at the workspace
  boundary and reuses the old report's Time pattern and fallback.
  The plugin now owns discovery, field selection and linked Markdown output.
- Compared with the old report, open titles, paths and estimates matched.
  The archived listing showed CPL-110's revised 2 hours over its initial
  3 days and CPL-1's missing estimate as “No estimate recorded”.
- For [CPL-82](CPL-82-CHROME_HTTPS_TRUST_READINESS.md), the configured
  example printed the card, section lookup located the execution log at
  line 238 and incoming references included CPL-119 and CPL-120.
  With CPL-122 the highest ID, the next suggestion was CPL-123.
- The whole-diff Gradle, ownership and simplicity reviews found no further
  changes. The root location scopes searches to the repository. Exercising
  the published tasks against real cards covers our configuration without
  keeping another parser or a second test project.

## Execution Log

- Dec 14 — The plugin supports Coupling's existing Time pattern and both
  directory defaults. Chose it for repository-wide paths and link searches.
- Dec 14 — Gradle abbreviated listWorkCards to listOpenWorkCards. The
  explicit :listWorkCards --card-status=archived failed because the root
  task was absent. Use the exact path to verify the new entry point.
- Dec 14 — Replaced the local open-card report, the sole use of the
  scripts:work-cards project. A tracked search across development, tests,
  CI and release found no remaining callers after migrating AGENTS.md and
  the checklist. Removed the task and settings include together.
- Dec 14 — Integrated in 7e2b02b68. No incoming links needed updating
  when moving this card to the archive.
