# CPL-127 — Choose how to generate Kotlin serialization models from GraphQL

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-17, low confidence):** 1 day.

Covers a current ecosystem survey, small feasibility probes and a decision
record. Gradle compilation and dependency resolution are the likely waits.
The largest uncertainty is how much custom behavior consumers actually need.
[CPL-126](../work_completed/CPL-126-build-warnings.md) documents the latest
fork change, but offers little evidence for sizing a replacement study.

## Goal and constraints

Recommend whether to keep or simplify the fork, adopt a maintained generator,
or rebuild the necessary subset with KotlinPoet. Keep the schema authoritative
and avoid returning to handwritten serialization classes. Minimize the code
and upgrade work Coupling owns while preserving the wire contract and Kotlin
multiplatform consumers.

This card ends with a recommendation. Keep probes temporary. Leave production
dependencies, generated APIs and build wiring unchanged.

## Feature flow

Question → current fork and consumer evidence → comparable generation probes
→ compatibility and maintenance comparison → recommended next step.

Today, `:libraries:json:gqlCodeGen` reads the
[main schema](../../server/src/jsMain/resources/schema.graphqls) and
[prerelease extensions](../../server/src/jsMain/resources/prerelease-schema.graphqls).
The [configuration](../../libraries/json/codegen.yml) and
[local visitor](../../libraries/json/gql-kotlin-generator-fork/cjs/visitor.js)
produce `Types.kt` for [commonMain](../../libraries/json/build.gradle.kts).
JVM and JS compile the models. JSON mappers convert domain values and server
resolvers consume typed inputs. The SDK also runs Apollo code generation.
Check which responsibilities actually overlap.

## Acceptance evidence

- Trace the fork's changes against upstream and follow generated members to
  callers. Distinguish required behavior from incidental output, especially
  map constructors, enum helpers, naming and field order.
- Date the survey and link primary documentation, releases or source for each
  plausible option. Include upstream GraphQL Code Generator Kotlin, Apollo
  Kotlin and other current schema-to-Kotlin tools. Identify whether each can
  produce shared serialization models directly, what needs customization and
  whether those customizations use supported APIs. Record early disqualifiers.
- Compare the fork, the strongest viable external option and a small
  KotlinPoet prototype on the same schema examples below. For KotlinPoet,
  identify the parser and schema merger, the Gradle task owner and the code
  we would maintain between parsing and emission. Include any dependencies
  that could actually be retired after checking other consumers.
- Record a comparison table separating demonstrated results, documentation
  and unknowns. Cover JVM/JS compilation, wire compatibility, consumer edits,
  diagnostics, reproducible output, upgrade history, migration effort and
  ongoing maintenance. Contrast the work to add a scalar or change a field
  in each approach. Explain what would change the recommendation.
- Give a rough cost and the smallest independently verifiable next slice for
  the preferred path, or a concrete trigger for reconsidering the fork.

### Shared examples

Use the current generator as the reference. Check generated Kotlin against
real consumers and compare serialized values, including round trips where
applicable. Record any checks that cannot be run within the time box.

| Example | What to verify |
| --- | --- |
| [PairResolver](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/entity/player/PairResolver.kt) | `GqlPairInput` accepts the expected list of typed player IDs and preserves their wire representation. |
| [PinnedPairMapper](../../libraries/json/src/commonMain/kotlin/com/zegreatrob/coupling/json/PinnedPairMapper.kt) | Nested input lists map correctly. Exercise omitted, null and defaulted values where the schema permits them. |
| [UserMapper](../../libraries/json/src/commonMain/kotlin/com/zegreatrob/coupling/json/UserMapper.kt) | `GqlUser` includes prerelease fields. Generate in both schema orders and assess any differences for callers. |

## Plan

1. Record and commit the start time before beginning the investigation.
2. Establish the consumer contract and shortlist candidates using current sources.
3. Run bounded probes, compare evidence and record the decision on this card.
   If no external candidate qualifies, document why and focus the probe on KotlinPoet.

## Execution Log

- Planned after CPL-126 exposed maintenance work in the fork's handling of
  serializer aliases and unchecked casts. No replacement selected.
