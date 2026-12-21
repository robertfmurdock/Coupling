# Agent Guidance

Coupling is a multi-module Gradle project. Its web client, backend services
and shared libraries use Kotlin/JVM and Kotlin/JS.

## Contribution Protocol

**Integrate continuously. Expose deliberately.** Assume every commit to
`master` will go live immediately. Before every commit, including intermediate
ones, answer this question in your review.

**If this commit went live right now, what would change for existing users,
and has that change been authorized?**

If approval is missing or unclear, preserve the existing experience. Gate all new
user-visible UI changes behind `ENABLE_PRERELEASE_FEATURES`. With the flag off,
preserve the current UI. Incorporate the owner's feedback and remove the gate
only after the owner approves promotion.

Pushing and releasing require the user's authorization. Before rehearsing a
release or deployment, [isolate external writes](agents.d/context/AGENT_ENVIRONMENT.md#release-rehearsals).

### Plan a slice

Deliver small commits that remain useful and safe to release if work stops
there. Include all required changes across layers. For card work, use one
card per commit and start the [commit subject](agents.d/context/ARCHITECTURE_CANONICAL.md#commit-subjects-and-contribution-data)
with its ID, as in `[CPL-94] Publish the JVM CLI download`.

Start with the simplest solution to the observed problem. Give additions a
clear home and follow a pattern we intend to maintain. Keep one-off diagnostics,
scripts and workarounds temporary. Record durable findings where future
contributors will look for them.

Defer abstractions, compatibility layers and configuration until a concrete
need appears, unless waiting would materially increase cost or risk. A bounded
inefficiency such as one extra retry can be cheaper than special handling with
its own failure modes. Ask about scope only when the tradeoff matters. Frame
the choice neutrally, for example, “Is the general version OK, or should this
cover only X?”

Remove a library, tool, or system in the same slice that removes its last
supported use. Check remaining consumers across development, tests, CI, and
release, and remove obsolete declarations, wiring, and documentation with it.
Record on the owning work card what changed, which use was the last, and how
you verified it was gone.

When changing tests, fixtures or build tasks, account for
[recurring verification time](agents.d/context/TESTING.md#verification-time).

### Test, implement and review

Before writing or running tests, state the behavior, owning boundary, proposed
contract, design, scenarios and expected failure. For user-visible changes,
describe what users will see with `ENABLE_PRERELEASE_FEATURES` on and off.

Treat build, packaging and release changes that affect what ships as behavior
changes. Preserve existing behavior unless the change is intentional. Do not
invent failing tests for documentation, mechanical edits or refactors that
preserve behavior.

After confirming a meaningful failure, describe the smallest implementation,
who owns it and how data flows before editing production code. Continue within
the agreed scope after these updates. Resolve material ambiguity or scope
changes with the user.

Run focused checks during red–green–refactor. Review test clarity and production design
separately. After a review fix, trace the revised path through its callers.
Ask what the fix itself could break and which input and assertion would expose
it. Repeat affected reviews and validate the final diff before committing or
archiving.

Every commit must pass `./gradlew check`. Review the complete slice and commit
passing tests and implementation together before starting the next slice.
Report validation results and gaps. Never describe unverified work as safe
to release. Keep routine pass counts and results out of cards and tracked logs.
Record consequential behavior, measurements and unmet acceptance criteria.

### Coordinate work

Use a [work card](agents.d/context/WORK_CHECKLIST.md) for multi-commit features
or handoffs. A single slice can state its design in conversation. Keep the
feature flow and plan current. Record shipped slices and consequential
decisions in the execution log as they happen. Before archiving, follow the
[closeout procedure](agents.d/context/WORK_CLOSEOUT.md#close-the-card),
including the whole-change review and retro.

Keep dependent TDD steps with one contributor by default. Delegate focused
investigations or reviews when a separate context serves a clear purpose and
session permissions allow it. Supply a compact brief, relevant paths,
constraints and expected results. Implementers still read the relevant tests.

Surface consequential errors in agent judgment promptly and record them in the
[failure log](agents.d/failure-log.md) before handoff, even if already corrected.

When RoB gives or revises lasting product or collaboration direction, preserve
his wording and its context in the [direction log](agents.d/direction-log.md).
Keep settled guidance in the document that owns it.

## Commands and Constraints

- For open work cards and their latest estimates, run
  `./gradlew -q listWorkCards`. See the
  [work-card checklist](agents.d/context/WORK_CHECKLIST.md#estimate-and-record-time)
  for the estimate format.

- Use `./gradlew` directly for build and validation so its existing approval can
  apply. Look for an existing task, fixture, or reusable script before writing a
  temporary wrapper. Extend the existing entry point when the workflow will
  recur, and put repeatable repository automation in Gradle tasks. Ordinary
  file/search/git tools remain appropriate for investigation and editing.
- Work and commit in the main checkout on `master`. Do not create separate Git
  worktrees or branches unless the owner asks: a fresh worktree has no build
  outputs, so its first `./gradlew check` rebuilds the whole repository, and it
  splits the slice from the owner's working tree. If the owner's uncommitted
  changes overlap the slice, ask how to handle them before validating.
- Focused validation: `./gradlew :module:task`. Full suite and completion gate:
  `./gradlew check`. Use `./gradlew test` or `./gradlew build` when the task needs them.
- If your harness approves commands by matching their text (for example,
  Codex's saved command rules), shell redirection, pipes, and wrappers can
  prevent the existing Gradle approval from matching. Use the execution tool's
  session output for logs.
- Run Gradle outside the agent sandbox using existing execution permissions and
  reuse daemons started outside it. Stop accidentally sandboxed daemons before
  browser runs; follow [browser execution guidance](agents.d/context/AGENT_ENVIRONMENT.md#browser-tests-and-sandboxed-daemons).
- Before retaining investigation or automation code, apply the
  [tooling purpose and lifetime guidance](agents.d/context/TOOLING_LIFETIME.md).
- Reuse established capabilities; keep changes scoped and consistent with local
  patterns. Investigate intentional-looking overrides before changing them.
- For GraphQL changes, keep schema, server, SDK, and tests synchronized. Deprecated
  APIs delegate through canonical command/mutation paths. Use
  `agents.d/utilities/graphql-ref-scan.sh <pattern>` for discovery, not verification.
- Cloud infrastructure access is **read-only** for agents across this project.
  Never modify cloud resources directly or through tooling or deployments.
  Permission to work on a card does not grant write access. Present exact, paste-ready
  commands in chat for the owner to review and run in CloudShell. Verify the
  result with read-only checks. Agents may use the deployed application with
  normal user credentials, including tests that create and clean up their own
  application data.
- Do not modify or bypass configured AWS profiles. For AWS/Gradle failures, follow
  the credential and daemon diagnosis in the
  [agent execution environment](agents.d/context/AGENT_ENVIRONMENT.md).

## Task-Based Guidance

Load the documents relevant to the work, not the entire context directory:

- [Architecture](agents.d/context/ARCHITECTURE_CANONICAL.md): ownership and cross-module design.
- [Testing](agents.d/context/TESTING.md): behavior changes and test edits.
  When writing or reviewing Testmints tests, use `$testmints` if installed. The
  [upstream Testmints skill](https://github.com/robertfmurdock/testmints/tree/master/skills/testmints)
  can be installed with `$skill-installer`.
  For UI, browser or E2E work, also read
  [Browser and UI testing](agents.d/context/TESTING_BROWSER.md); for endpoint,
  SDK or E2E suites and the local stack, the
  [local integration environment](agents.d/context/TESTING_LOCAL_ENVIRONMENT.md).
- [Production code style](agents.d/context/PLAYBOOK_CODE_STYLE.md): production source edits.
- [Domain philosophy](agents.d/context/PERSONA.md#collaboration-metrics-and-team-agency):
  product language, collaboration metrics, visualizations, and recommendations.
- [Contribution visualizations](agents.d/context/CONTRIBUTION_VISUALIZATIONS.md):
  adding or changing a visualization, including its data flow and shared design
  conventions such as series colors. Update its inventory and conventions in the
  same change.
- UI adjustments: consult the Modern Web Guidance skill before changing HTML,
  CSS, client-side interactions, or accessibility behavior. Search for the relevant
  pattern and read the applicable guidance; preserve established visuals and
  placement unless a change is authorized. If the skill is unavailable, report
  that gap and consult current authoritative web-platform documentation.
- [GraphQL](agents.d/context/PLAYBOOK_GRAPHQL.md): schema, operations, and mutation routing.
- [Gradle](agents.d/context/GRADLE_PLAYBOOK.md): build logic, dependencies, automation, or build failures.
  For failures from the agent's sandbox, daemons or AWS credentials, use the
  [agent execution environment](agents.d/context/AGENT_ENVIRONMENT.md).
  Use `$gradle-best-practices` when reviewing or changing Gradle build logic.
- [GitHub Actions](agents.d/context/GITHUB_ACTIONS_PLAYBOOK.md): workflow changes.
- [Context index](agents.d/context/README.md): further task-specific references.

These committed documents are ready to read on a fresh checkout; no bootstrap or
context generation is required. Edit each convention in its authoritative document.
