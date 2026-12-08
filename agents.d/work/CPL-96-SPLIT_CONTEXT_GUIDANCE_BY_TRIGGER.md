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

- Each core document holds only what its trigger always needs. Each new
  document has an index row with a concrete trigger and a link from its parent.
- Every `*.md#anchor` and relative `.md` link that points at moved content
  resolves after the move. Check: script the links before and after each slice
  and diff them.
- The word counts for the core documents are recorded here before and after.

## Plan

1. **Work cards.** Move resume-and-close steps 5–7, the closeout review, and
   archiving and reopening into `WORK_CLOSEOUT.md`. Move visual evidence next
   to browser testing. Tighten "Prefer Existing Delivery Evidence", and replace
   restatements of the AGENTS.md protocol with links.
2. **Gradle.** Move sandboxed daemons, AWS SSO and daemon diagnosis into an
   agent-environment troubleshooting document. Move "Tooling Purpose and
   Lifetime" to a general home outside the Gradle playbook.

## Execution Log

- 2026-12-07 — Opened at the maintainer's request after the CPL-94
  retrospective, which promoted several rules into these documents.
- 2026-12-07 — Slice: testing split. `TESTING.md` (2,497 → 754 words) keeps
  intent, resuming, boundaries, TestMints discipline, test design and focused
  contexts. UI suite choice, browser evidence, production composition and
  browser diagnostics moved to `TESTING_BROWSER.md` (1,250). The local
  integration environment is about the SDK, SSM and the local stack, not the
  browser, so it got its own `TESTING_LOCAL_ENVIRONMENT.md` (408). Two
  general paragraphs, about consolidating broader checks and verifying
  behavior rather than source text, had been nested under the UI-suite
  heading. They stayed in core. Both new files have index and AGENTS.md
  triggers, and core links to them from the boundary section. A temporary
  link check over every tracked `*.md` found no new broken links. The only
  three, a deleted file cited by an archived card and two app routes, were
  broken before the move.
