# Production Code Style

Load for production source edits. For tests, use [TESTING.md](TESTING.md); for
illustrative production patterns, consult [FEW_SHOT_CODE_STYLE.md](FEW_SHOT_CODE_STYLE.md).
The contribution sequence is defined in [AGENTS.md](../../AGENTS.md).

## Design

- Strongly prefer Kotlin for implementation and tests, including Kotlin/JS
  for browser clients. Follow the owning module's existing data-loading,
  state and testing conventions. If a host or tool requires JavaScript,
  keep its adapter small and put application behavior in Kotlin.
- Try the ordinary implementation in its intended setting first. When a
  limitation affects a design choice, show RoB what happens and discuss the
  tradeoffs together before adding a workaround or optimization.
- Route callers through the same implementation of a behavior. Make normal
  traffic, local development, and tests exercise the same entry points and
  application flow wherever the boundary allows. Keep adapters small by limiting
  them to translating inputs and outputs and supplying the transport or
  dependencies the shared flow needs.
- Minimize branches and evaluate each rule once at the boundary that owns it.
  Pass the validated value or decision forward so downstream code can use it
  directly. Check again when a new trust boundary or a change in state requires
  a fresh decision.
- Prefer small functions with one clear responsibility; target fewer than ten lines
  when that improves clarity, rather than extracting merely to satisfy a count.
- Name intent, not implementation. Extract well-named private functions when they
  make the flow easier to follow.
- Give one concept the same name wherever it appears, and rename every occurrence
  together when its meaning changes. Don't make correctness depend on names
  matching when a typed link, such as a shared constant or a Gradle attribute,
  can connect the pieces instead.
- Prefer immutable data and functional/composable transforms (`map`, `filter`,
  `fold`) over inheritance-heavy designs and mutable accumulators.
- Reuse established capabilities. Introduce abstractions when demonstrated demand
  and stable semantics justify them, not for hypothetical future needs.
- When a caller needs a visual variation, prefer a focused component parameter
  over parent CSS that overrides a child component’s internal styles. Keep
  the existing appearance as the default for other callers.
- When shared behavior depends on a capability, have the producer express it
  through the contract at that boundary. An event formatter can select its
  format from an explicitly structured payload and use the logger name for
  attribution.
- Make ownership and contracts explicit; follow the architecture guidance for
  cross-module changes. Keep edits scoped to the requested outcome.
- Preserve established visual placement when changing semantics or keyboard
  navigation. Ask the user before repositioning existing controls or changing
  header arrangements unless that layout change is already authorized.
- Write accessible names and descriptions as clear, natural phrases when spoken,
  with enough context to identify the control and its purpose. Consider how a
  screen reader user encounters them independently of surrounding visual content.
- Prefer code that expresses its intent. Retain comments explaining reasons and
  constraints that the code cannot express. Comments describe the code as it
  is, not how it changed: leave replaced approaches and the reasons for a
  switch to the commit message. Notes on when a temporary measure, such as a
  dependency pin, should be removed remain appropriate.

## Deployment Configuration

Externalize deployment configuration. Supply values that vary by deployment
through configuration inputs, including resource IDs, endpoints, data
namespaces, and secret references. Keep application code and shared deployment
tasks reusable across environments. A new deployment using the same topology
should be expressible by copying an existing configuration and changing the
relevant values. See [The Twelve-Factor App, Config](https://12factor.net/config)
and the [Coupling deployment contract](ARCHITECTURE_CANONICAL.md#build-and-deployment).

## Visual Character

Coupling aims for a playful game-show feel with an eclectic, Price Is Right-inspired
palette. Preserve its energy, vivid accents, and varied control colors rather than
standardizing the UI into a muted or uniform palette. Accessibility improvements
should retain that character: readable text can use a darker related shade while
bright borders, backgrounds, artwork, and accents carry the color. Review palette
changes in the surrounding page as well as in isolated samples; obtain approval
for visual changes within the task's agreed scope.

Player cards behave like playing cards. Reuse `PlayerCard` at a consistent
size within a group. The card owns its proportions, portrait area and label
fitting. Callers can choose a size, supply a portrait through the component
API or scale a group as a unit. Keep parent styles out of card internals.

## Kotlin/JS Interop

- The `jstools` convention enables Kotlin's plain-object plugin.
- For known JavaScript request/configuration shapes, prefer
  `@JsPlainObject external interface` types and generated factories over `json`,
  `dynamic`, or chained `unsafeCast`s.
- Keep `Json` for genuinely open-ended maps; localize unavoidable JavaScript casts
  to external bindings or test-double boundaries.
- Follow `libraries/repository/dynamo/.../external/awsdynamoclient/Aws.kt` for the
  local pattern.

## Formatting

Follow local Kotlin formatting. Break long chains before `?.` and assertion calls:

```kotlin
data["version"]
    ?.jsonPrimitive
    ?.content
    .assertIsEqualTo("1.2.4")
```

## Deprecation

Establish and test the replacement's behavior before deprecating the old API.
Document why, the replacement, and removal timing. Keep deprecated paths delegated
to canonical behavior and cover both supported APIs. For GraphQL, follow the
[GraphQL playbook](PLAYBOOK_GRAPHQL.md).
