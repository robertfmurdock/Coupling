# Agent Guidance

Coupling is a multi-module Kotlin/JVM and Kotlin/JS application. Before
working, use the [context index](agents.d/context/README.md) to load the
guides for your task. Edit conventions in their owning guides.

## Contribution Protocol

**Integrate continuously. Expose deliberately.** Assume every commit will
ship immediately from `master`. Before each commit, including intermediate
ones, answer this question in your review.

**If this commit went live right now, what would change for existing users,
and has that change been authorized?**

Commit only changes you would recommend pushing immediately. If a known risk
would make you advise holding the push, resolve it or deliver a smaller safe
slice. Keep the risky part out of the commit even when local checks pass.

Preserve existing behavior unless the change is intentional and authorized.
Gate new user-visible UI changes behind `ENABLE_PRERELEASE_FEATURES`. Keep
the current UI with the flag off. Incorporate owner feedback and remove
the gate only after the owner approves promotion.

Pushing and releasing require user authorization. Before rehearsing a
release or deployment, [isolate external writes](agents.d/context/AGENT_ENVIRONMENT.md#release-rehearsals).

### Plan a slice

Deliver small, independently releasable commits. Include all required layers
so each change remains useful if work stops there. For card work, use one card
per commit and [prefix the subject](agents.d/context/ARCHITECTURE_CANONICAL.md#commit-subjects-and-contribution-data)
with its ID, e.g. `[CPL-94] Publish the JVM CLI download`.

Choose the simplest design that meets an observed need. Reuse existing
patterns and investigate deliberate overrides. Prefer a bounded extra retry
to complex special handling. Defer speculative abstractions, configuration
and compatibility layers unless waiting adds material cost or risk. Raise substantial tradeoffs
neutrally. Resolve material ambiguity and scope changes with the user.
Plan for [verification time](agents.d/context/TESTING.md#verification-time)
when changing tests, fixtures or build tasks.

When removing the last supported use of a dependency, tool or system, check
development, tests, CI and release. Remove it and its obsolete wiring, declarations
and docs in that slice. Record the last use, removal and verification on the card.

### Test, implement and review

1. Before writing or running tests, state the behavior, boundary, contract,
   design, scenarios and expected failure. For user-visible changes describe
   both flag states. Treat changes to what ships as behavior. Skip artificial
   failures for docs, mechanical edits and behavior-preserving refactors.
2. After confirming a meaningful failure, describe the smallest implementation,
   ownership and data flow before production edits. Continue within scope
   after both updates.
3. Run focused checks during red–green–refactor. Review test clarity and
   production design separately. After fixes, trace callers, identify what could now break
   and which input and assertion would catch it. Repeat affected reviews
   and validation before committing or archiving.
4. Run `./gradlew check` and review the complete diff before every commit.
   Commit passing tests and implementation together before the next slice.
   Report results and gaps. Omit routine pass counts and results from cards
   and tracked logs. Never call unverified work release-safe.

### Coordinate work

Use a [work card](agents.d/context/WORK_CHECKLIST.md) for multi-commit work
or handoffs. A single slice can state its design in conversation.

Default to one contributor for dependent TDD steps. Delegate focused investigations
or reviews when a separate context helps and permissions allow. Provide
paths, constraints and expected results. Implementers read the relevant tests.

Report consequential judgment errors promptly and [record them](agents.d/failure-log.md)
before handoff, even if corrected. Preserve RoB's lasting direction and
revisions in the [direction log](agents.d/direction-log.md).

## Commands and Constraints

- Work in the main checkout on `master`. Create branches or worktrees only
  on owner request. Ask before validating if owner edits overlap your slice.
- Run `./gradlew` directly outside the sandbox. Avoid wrappers, pipes and
  redirection so approvals apply. Read session output. Reuse unsandboxed
  daemons and [stop sandboxed ones before browser runs](agents.d/context/AGENT_ENVIRONMENT.md#browser-tests-and-sandboxed-daemons).
  Use `./gradlew :module:task` for focused checks and `./gradlew -q listWorkCards`
  for open cards and estimates.
- Default to the [persistent Compose services](agents.d/context/TESTING_LOCAL_ENVIRONMENT.md#reuse-the-local-stack)
  for tests and probes. Before adding a container, explain what requires isolation.
- Reuse tasks and fixtures. Keep probes temporary. Extend existing entry
  points for recurring work and put repository automation in Gradle.
  Apply [tooling guidance](agents.d/context/TOOLING_LIFETIME.md) before
  retaining investigation code.
- **Cloud infrastructure is read-only for agents**, including through tools
  and deployments. Never change or bypass AWS profiles. Give the owner exact
  CloudShell commands for changes and verify results read-only. Normal use
  of deployed apps is allowed, including tests that create and clean up their
  own application data.
