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

## Feature Flow

Today the scripts project parses open cards. After migration, contributors
run root Gradle tasks → the plugin reads agents.d/work and work_completed
→ the console shows linked titles and latest Time estimates, a requested
section, incoming links or a suggested CPL number. Authors still edit and
move files following the [checklist](../context/WORK_CHECKLIST.md).

## Acceptance evidence

Compare open titles, paths and estimates with the existing report. Check a
revision and a missing estimate, read an archived section, find a known
link and compare the suggested ID with both directories. These read-only
checks cannot reserve an ID. Check live instructions and build wiring for
remaining uses of the local task.

## Plan

1. Record and commit the start.
2. Replace the scripts report with the published root plugin and update
   contributor commands together. Exercise the reports and review closeout.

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
