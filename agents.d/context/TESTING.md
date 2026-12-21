# Testing

Load before changing behavior or tests. The contribution sequence and commit gate
are defined in [AGENTS.md](../../AGENTS.md).

## Tests Express Intent

Declare the behavior and observable contract before writing a focused scenario.
Confirm it fails for missing behavior, not syntax or setup. Implement the smallest
solution, refactor with tests green, and commit tests with implementation.

Test at the behavior’s owning boundary. Anchor confidence at the highest affected
level, with variations below it. Preserve existing constraints; do not invent
failing tests for documentation, mechanical edits, or behavior-preserving refactors.
Build, packaging and release wiring that changes an artifact users or deployments
consume is behavior. Its owning boundary is usually a verification task on that
artifact, run by `check`, as `verifyNpmPackage` and `verifyCliDownloads` are.

### Resuming an Inherited Implementation

Inspect prior commits, tests, and red/green evidence before choosing the next test.
Reuse evidence that still applies to the current contract and source; record its
provenance and gaps. Do not remove working code merely to replay completed TDD.

Test uncovered contracts at their owning boundary. When test sensitivity is
uncertain, use a small reversible fault grounded in a plausible regression, confirm
the intended assertion fails, then restore and rerun. Avoid repeated fault checks
that add no evidence. Prior results do not replace the current full-suite gate.

## Verification Time

When planning a change, estimate the extra work each contributor and CI run
will incur. Count repeated setup and waits across fixture callers, browser
scenarios and Kotlin targets. Choose the cheapest boundary that still catches
the regression. If the cost could be substantial, state how you'll measure it.

For changes that could affect runtime, save comparable timings before
overwriting reports. During review, inspect
affected cases in `build/test-results/<task>/TEST-*.xml` and check which
build tasks now run on each push. Cached results supply no fresh timings.
Without a baseline, compare absolute times with nearby cases. Remove avoidable
slowdowns before committing. If a material cost remains, show the owner the
measured impact, what it proves and the alternatives for a decision.

## Choosing a Test Boundary

Treat hard setup, extensive mocks and real waits as design feedback. Ask what
each proves. If they only reach a decision, consider separating that decision
from orchestration and testing it directly. Keep integration coverage for the
interaction itself. Prefer a controlled clock or a bounded wait for an
observable event over a fixed delay.

Choose the narrowest boundary that observes the behavior; add broader coverage
when the contract crosses it:

- **Unit:** in-process logic, data rules, adapters, or actions at their local
  boundary, with collaborator doubles where useful. Put platform-specific behavior
  in the matching source set.
- **UI/component:** rendered content, input, dispatched actions, and local navigation
  with stubbed dispatchers. A memory router can prove destinations, disclosure,
  and focus without services.
- **Endpoint/API:** SDK calls against the running service for network contracts
  and service-dependent behavior, without a browser.
- **End-to-end/system:** browser flows through the assembled client and server for
  route/auth/service wiring. Keep diagnostic harness tests separate from product flows.

Choose by the capabilities the assertion needs, not the suite’s label. For UI and
client work, choose the suite with
[Browser and UI Testing](TESTING_BROWSER.md#choose-the-ui-suite-before-writing-the-test).
Endpoint and E2E suites run against the
[local integration environment](TESTING_LOCAL_ENVIRONMENT.md).

Exercise automatic work through the operation that promises it. For example,
call the migration party repository's `load()` against local DynamoDB and verify
the returned party and persisted changes before wiring in catalog selection.

When adding lower-level coverage, consolidate redundant broader checks while
preserving distinct integration evidence. Resolve any overlap the same way:
trim the broader check and keep the cheaper one. A variation stays at the
broader level only when it shows a problem only through the integration. Assert actual selection/state when that
is the claim; an option’s existence does not prove it is selected.

Find reusable patterns with `rg --files`. Verify behavior, not source text or
plumbing: assert a rendered value rather than a query’s field name. Group related
observations; keep distinct scenarios explicit. Avoid imagined edge-case matrices
or passing tests with no additional intent.

If a test seems to need wider access to a helper, revisit the design. Exercise
the owning operation or refactor the steps so their effects are observable there.
If a distinct responsibility emerges, extract a collaborator and test the
contract its production caller uses. See
[The Practical Test Pyramid](https://www.martinfowler.com/articles/practical-test-pyramid.html#but-i-really-need-to-test-this-private-method).

## TestMints Phase Discipline

- Use the module's existing TestMints patterns. Assert with minassert's
  `assertIsEqualTo` rather than `kotlin.test` assertions, and migrate a test's
  assertions when you substantively edit it.
- `setup` arranges scenario-specific data, collaborators, and the world enabling
  the behavior. Prerequisite actions belong here; do not hide the behavior being
  tested in setup.
- `exercise` contains the externally meaningful trigger, or the deliberate sequence
  that is itself the contract.
- `verify` contains assertions. Carry the exercise result and required observations
  forward explicitly.
- Name the bounded behavior under test. Split scenarios with different subjects
  instead of hiding them in a generic factory.
- Prefer equality assertions that explain the expected result over symbolic
  presence/type checks that do not establish behavior. Stay structural: compare
  a whole data object, list or map in one equality rather than checking fields,
  sizes or membership one at a time. This produces clearer diffs and also
  catches unexpected extra content.

## Test Design Is Different from Production Design

Keep scenarios readable at the call site. Prefer explicit data and some duplication
to helpers that obscure intent; production function-size and deduplication rules
do not transfer mechanically to tests. Use immutable data where helpful without
hiding arrangement or observations in transformation pipelines. Follow local
formatting, breaking chains before `?.` and assertions.

Weigh the plainness of a standard interaction, like `saveButton.click()`,
against the expressiveness of wrapping it in a named method. Usually the plain
form is better. Its repeatable structure lets a reader be sure what happened
without digging into a helper. Name a step when it carries meaning the plain
calls don't, such as a wait for a save to finish, and define it where readers
already look.

When adding an alternative API, cover both supported paths. Preserve legacy
behavioral assertions through migrations; do not weaken a test merely to make the
implementation pass. If a test reveals an incorrect contract, revise the declared
intent explicitly before changing it.

## Focused Contexts

Use the relevant tests and fixtures, not a wholesale dump of test suites or logs.
When delegating test investigation or review, pass a compact behavior/design brief,
relevant paths, constraints, and expected deliverables. An implementer must still
read the tests it needs to satisfy. Review tests for intent and production code for
design; neither review substitutes for the other.
