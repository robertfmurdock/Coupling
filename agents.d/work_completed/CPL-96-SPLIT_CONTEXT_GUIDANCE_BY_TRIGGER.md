# CPL-96 — Agents load only the guidance their task needs

**Work card protocol: 3**

## Goal and constraints

The three largest context documents are loaded whole for common tasks, but
most of their length only applies to some of them. `TESTING.md` is 2,497
words, read for every behavior change, and about 1,450 of them are
browser-specific. `WORK_CHECKLIST.md` is 3,127 words, and its closeout
material is read once per card. `GRADLE_PLAYBOOK.md` is 2,237 words, and its
agent-environment troubleshooting is only needed after a failure.

Split each document by when its content is needed. Each split-off document
gets a concrete trigger in the [context index](../context/README.md), and the
parent links to it where the need arises. A rule an agent doesn't load is one
it doesn't follow, so no rule may lose its trigger. Move content without
changing what it says, except for the planned dedup and the tightening of
"Prefer Existing Delivery Evidence". Repair every inbound link, including
links in archived cards and cleanup logs, since files moved.

## Feature flow

Task → [AGENTS.md](../../AGENTS.md) task-based guidance → context index
"When to read" trigger → core document → link at the point of need →
contextual document.

## Acceptance evidence

- [x] Each core document holds only what its trigger always needs. Each new
  document has an index row with a concrete trigger and a link from its parent.
- [x] Every `*.md#anchor` and relative `.md` link that points at moved content
  resolves after the move. A temporary link check over every tracked `*.md`,
  run after each slice, matches the pre-card baseline, whose three entries were
  already broken.
- [x] Word counts, before → after:

  | Core document (loaded by its trigger) | Before | After | Moved to |
  | --- | --- | --- | --- |
  | `TESTING.md` (every behavior change) | 2,497 | 825 | `TESTING_BROWSER.md` (1,536), `TESTING_LOCAL_ENVIRONMENT.md` (408) |
  | `WORK_CHECKLIST.md` (every multi-commit task) | 3,127 | 1,878 | `WORK_CLOSEOUT.md` (1,049), visual evidence → `TESTING_BROWSER.md` |
  | `GRADLE_PLAYBOOK.md` (every build edit) | 2,237 | 1,446 | `AGENT_ENVIRONMENT.md` (564), `TOOLING_LIFETIME.md` (320) |

  A multi-commit behavior change that touches the build used to load about
  7,860 words from these three. It now loads about 4,150 plus whatever its
  triggers add. The index and AGENTS.md grew by about 190 words for the new
  triggers.

## Outcome

Guidance loads by trigger. Core testing, work-card and Gradle guidance is about
half its former size. Browser testing, the local stack, card closeout, agent
environment diagnosis and tooling lifetime are each read when their trigger
applies.

## Plan

Complete.

## Closeout review

Evidence walkthrough, using the refactor stages: caller → changed boundary →
collaborators, and the checks showing behavior held.

- **Caller.** An agent starts from AGENTS.md's task-based guidance and the
  context index. Both gained a row or line for each new document, with the
  condition that triggers it. Core documents link to the split-off document
  where the need arises: Testing's boundary section links to browser suite
  choice and the local environment, the checklist's last delivery step links
  to closeout, and the Gradle playbook's opening links to the environment and
  tooling documents.
- **Changed boundary.** Content moved under the same heading text, so anchors
  changed only their file name. Before each commit, a line-by-line comparison
  of the old file against its new homes showed only the intended changes. For
  the work-card rewrite, that comparison caught three rules lost in the first
  draft, which were restored.
- **Collaborators.** Inbound links in active docs, utilities, e2e READMEs,
  archived cards and cleanup logs were repointed, and the link check matches
  the pre-card baseline. The browser doc's references to sandbox handling now
  point at the environment doc instead of the Gradle playbook.

Decision notes:

- The local integration environment got its own document rather than joining
  browser testing. It covers SDK passwords, SSM and `:server:start`, which
  endpoint work needs without any browser.
- Two paragraphs nested under the old UI-suite heading are general testing
  rules and stayed in core.
- `#resume-deliver-and-close` stays in the checklist as the delivery entry
  point, because archived cards link to it for the whole procedure.

Remaining gap: `ARCHITECTURE_CANONICAL.md` is 1,435 words, and Build and
Deployment is about 580 of them. Split it when it next grows.

## Execution Log

- 2026-12-07 — Opened at the maintainer's request after the CPL-94
  retrospective, which promoted several rules into these documents.
- 2026-12-07 — Slice: testing split. `TESTING.md` (2,497 → 825 words) keeps
  intent, resuming, boundaries, TestMints discipline, test design and focused
  contexts. UI suite choice, browser evidence, production composition and
  browser diagnostics moved to `TESTING_BROWSER.md` (1,366). The local
  integration environment is about the SDK, SSM and the local stack, not the
  browser, so it got its own `TESTING_LOCAL_ENVIRONMENT.md` (408). Two
  general paragraphs, about consolidating broader checks and verifying
  behavior rather than source text, had been nested under the UI-suite
  heading. They stayed in core. Both new files have index and AGENTS.md
  triggers, and core links to them from the boundary section. A temporary
  link check over every tracked `*.md` found no new broken links. The only
  three, a deleted file cited by an archived card and two app routes, were
  broken before the move.
- 2026-12-07 — Slice: work-card split. `WORK_CHECKLIST.md` (3,127 → about
  1,860 words) keeps opening, planning, writing, reviews, cross-card
  coordination, evidence and delivery. Whole-change review, the closing steps,
  reconciling older cards, the closeout review, and archiving and reopening
  moved to `WORK_CLOSEOUT.md` (about 1,050). Visual evidence moved to
  `TESTING_BROWSER.md`, next to the design review that triggers it.
  "Prefer Existing Delivery Evidence" was rewritten into one paragraph per
  concern. It now also holds the provisioning and tooling limits from
  planning, and the acceptance bullet links to it instead of restating it.
  Delivery steps 2–3 now link to the AGENTS.md slice protocol instead of
  restating it. A line-by-line comparison was used to confirm that every
  rewritten rule survived. It caught three lost in the first draft (try
  alternatives before adding logs, record the health observation, investigation
  ideas aren't closure requirements), which were restored. Inbound anchors,
  including `#resume-deliver-and-close` in archived cards, still resolve.
- 2026-12-07 — Slice: Gradle split. `GRADLE_PLAYBOOK.md` (2,237 → 1,446
  words) keeps build logic. AWS parameters and provisioning, AWS SSO and
  daemons, and sandboxed browser runs moved to `AGENT_ENVIRONMENT.md`.
  "Tooling Purpose and Lifetime" moved to `TOOLING_LIFETIME.md`, since AGENTS.md
  and the work checklist apply it outside Gradle. Finding: BSD `sed` ignores
  `\|` alternation, so the first repoint silently skipped two anchors. The link
  check caught it, and the anchors were repointed one at a time.
- 2026-12-07 — Completed the closeout review, then closed.
