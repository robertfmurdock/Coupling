# Agent Guidance

Coupling is a multi-module Gradle project with Kotlin/JVM and Kotlin/JS: a web
client, backend services, and shared libraries.

## Contribution Protocol

**Integrate continuously. Expose deliberately.** Assume every commit will be
pushed to `master` and released immediately. Even a technically correct change
can be unsafe to release if it exposes users to behavior that hasn't received
the appropriate review.

Before every commit, including intermediate ones, answer this question in
your review. **If this commit went live right now, what would change for
existing users, and has that change been authorized?** If authorization is
missing or unclear, preserve the existing experience until approval.

Deliver meaningful features as small, independently releasable test-plus-
implementation commits. Start each commit subject for card work with its card in
brackets, for example `[CPL-94] Publish the JVM CLI download`. Use one card per
commit; see [commit subjects](agents.d/context/ARCHITECTURE_CANONICAL.md#commit-subjects-and-contribution-data). Each commit must pass the full test suite and be safe to
push and release; it must remain useful and safe if subsequent work stops.
Treat successful validation as a commit gate; do not repeat routine test-pass
results or counts in work cards or tracked logs. Record durable findings, actual
behavior/performance evidence, and unmet acceptance gaps when they matter.

Prefer additions we can build on. When adding content, logging, tooling, or
systems, start with a small change that serves a real need and fits an established
pattern or one we intend to maintain. Give it a clear home and make the next
likely extension straightforward. Keep one-off diagnostics, scripts, and
workarounds temporary, and record any durable findings in the appropriate place.

Defer speculative complexity until a concrete need appears. Add compatibility
layers, abstractions, configuration, and generalized machinery when a real use
case requires them, unless waiting would materially increase the cost or risk of
addressing that need.

Build the simplest solution that addresses the observed problem. Added
complexity has a cost: do not add classification, filtering, or special-case
handling to optimize rare cases unless that cost is justified. Accept small,
bounded inefficiencies, such as an extra retry or a redundant run, over
machinery that brings its own failure modes. Ask about narrowing or elaborating
the simple version only when its costs feel substantially impactful; most are
not worth a question. Frame such questions neutrally ("Is the general version
OK, or should this cover only X?"), not as a downside of the simple version.

Remove a library, tool, or system in the same slice that removes its last
supported use. Check remaining consumers across development, tests, CI, and
release, and remove obsolete declarations, wiring, and documentation with it.
Record on the owning work card what changed, which use was the last, and how
you verified it was gone.

Gate new user-visible UI changes behind the shared `ENABLE_PRERELEASE_FEATURES`
flag. Preserve the existing experience when the flag is disabled. Incorporate
the owner's feedback and remove the gate only after the owner approves promotion.

Before writing or running tests, call the shot. State the behavior, affected boundary,
proposed contract/design, scenarios, and expected failure. For user-visible
changes, describe what users will see with `ENABLE_PRERELEASE_FEATURES` enabled
and what they will see with it disabled.

After confirming a meaningful failure and before production edits, state the
smallest implementation, ownership, and data flow. Use concise prose or a
diagram when useful. Continue after these updates within the agreed scope.
Resolve material ambiguity or scope changes with the user.

Consider [recurring verification time](agents.d/context/TESTING.md#verification-time)
when planning a slice that changes tests, fixtures or build work.
Run focused checks during red–green–refactor, then `./gradlew check` and review the
complete slice before committing. Commit passing tests and implementation together
before starting the next slice. Preserve existing behavior unless intentionally
changed, and include required cross-layer changes in the same commit. Do not invent
failing tests for documentation, mechanical edits, or behavior-preserving refactors.
Build, packaging and release wiring that changes what ships is behavior, not a
mechanical edit.
Report validation results and gaps; do not call an unverified slice release-safe.
After a review fix, read the final diff through its callers. Ask what the fix
itself could break and which input and assertion would expose it. Repeat the
affected reviews and validate the revised tree before committing or archiving.

Pushing and releasing require the user's authorization. Before rehearsing a
release or deployment, [isolate external writes](agents.d/context/AGENT_ENVIRONMENT.md#release-rehearsals).

Surface consequential errors in agent judgment promptly and record them in the
[failure log](agents.d/failure-log.md) before handoff, even if already corrected.

Use a [work card](agents.d/context/WORK_CHECKLIST.md) for multi-commit features or
handoffs. Keep the feature flow and brief plan aligned as the design evolves.
Append shipped slices and consequential decisions to the execution log as they
happen. A single slice can declare its design in the conversation. Default to
one contributor for dependent TDD steps. Delegate focused investigations or reviews
when a separate context has a clear purpose and session permissions allow it.
Hand off a compact brief, relevant paths, constraints, and expected results;
implementers still read the relevant tests. Review test clarity and production
design separately. Before archiving a card, use the
[closeout review](agents.d/context/WORK_CLOSEOUT.md#closeout-review) to trace
component provenance and walk through the feature with test examples. Resolve
in-scope findings in the
[whole-change refactor pass](agents.d/context/WORK_CLOSEOUT.md#whole-change-refactor-pass).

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
