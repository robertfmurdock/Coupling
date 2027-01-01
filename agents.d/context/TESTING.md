# Testing

Load before changing behavior or tests. The contribution sequence and commit gate
are defined in [AGENTS.md](../../AGENTS.md).

## Tests Express Intent

Confirm the focused scenario fails because the intended behavior is missing.
Fix syntax or setup errors before treating a failure as evidence.

For changes to what ships, verify the artifact that users or deployments
consume. For example, `check` runs `verifyNpmPackage` and `verifyCliDownloads`.

### Resuming an Inherited Implementation

Inspect prior commits, tests, and red/green evidence before choosing the next test.
Reuse evidence that still applies to the current contract and source; record its
provenance and gaps. Do not remove working code merely to replay completed TDD.

Test uncovered contracts at their owning boundary. When test sensitivity is
uncertain, use a small reversible fault grounded in a plausible regression, confirm
the intended assertion fails, then restore and rerun. Avoid repeated fault checks
that add no evidence. Prior results do not replace the current full-suite gate.

## Verification Time

Estimate the extra work on each developer machine and CI run. Count setup
and waits across all callers of a shared fixture, browser scenarios and Kotlin
targets. If the cost could be substantial, plan how to measure it.

Save baseline timings before a run overwrites them. Review affected cases in
`build/test-results/<task>/TEST-*.xml` and check which tasks now run on each
push. Cached results give no fresh timings. If you lack a baseline, compare
the new cases with similar ones. Remove avoidable delays. If a substantial
cost remains, show the owner the measured impact, the coverage it buys and
the alternatives for a decision before committing.

## Choosing a Test Boundary

Keep a representative check at the highest affected level. Exercise each
variation at the cheapest level that can catch its failure. Trim duplicate
coverage from broader tests while preserving the interactions only they prove.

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

For client work, see [Choosing a UI suite](TESTING_BROWSER.md#choose-the-ui-suite-before-writing-the-test).
Endpoint and E2E suites use the [local integration environment](TESTING_LOCAL_ENVIRONMENT.md).

Exercise automatic work through the operation that promises it. For example,
call the migration party repository's `load()` against local DynamoDB and verify
the returned party and persisted changes before wiring in catalog selection.

When repeated work can leak resources even on success, measure the resource
at the boundary that owns cleanup. Take a baseline, run a short batch of
the actual operation, allow a bounded time for cleanup, and check that the
count returns to baseline or below. For example, `localExpressSmoke` counts
unreaped `ssl_client` processes around repeated HTTPS health checks in the
Caddy container started by `composeUp`.

Ask what complicated setup, extensive mocks or real waits prove. If they
only help reach a decision, consider separating it from orchestration and
testing it directly. Prefer a controlled clock or a bounded wait for an
observable event over a fixed delay.

Find reusable patterns with `rg --files`. Assert the behavior the caller
observes. For example, check the rendered value or which option is selected.
A query field or a list of options alone cannot establish either result.
Group related observations, keep distinct scenarios explicit and skip cases
that add no evidence.

If a test seems to need wider access to a helper, revisit the design. Exercise
the owning operation or refactor the steps so their effects are observable there.
If a distinct responsibility emerges, extract a collaborator and test the
contract its production caller uses. See
[The Practical Test Pyramid](https://www.martinfowler.com/articles/practical-test-pyramid.html#but-i-really-need-to-test-this-private-method).

## Interpreting Test Results

**Changed behavior.** Before updating inputs or expectations, trace the
first meaningful difference and identify the contract each assertion protects.
A redesigned pairing flow may require different clicks. Keep the check that
saved pairs survive a reload. Preserve the original inputs when compatibility
with them is part of the contract.

**Cross-target agreement.** JVM and JS can share a faulty calculation.
Check agreement and verify both results against a small example whose
expected outcome follows independently from the domain rule.

**Distorted comparisons.** Set aside results affected by a known defect.
If the fix is in scope, make it and repeat the comparison under equivalent
conditions before drawing conclusions. Otherwise, report the limitation and
leave the affected question open.

## TestMints Phase Discipline

When designing an interface, sketch `exercise` from the caller's perspective
first. What should the caller supply and what should they learn from the
result? Use that example to shape the operation before building its fixture.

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
