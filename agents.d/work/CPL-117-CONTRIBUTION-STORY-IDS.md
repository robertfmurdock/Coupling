# CPL-117 — Preserve multiple story IDs on contributions

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-11; low confidence):** 3 days. Covers design,
compatibility, implementation across contribution storage and consumers, and
validation. The largest uncertainty is the treatment of existing stored strings
and independently deployed API clients; revisit the estimate after tracing those
contracts. This is not calibrated against a directly comparable completed card.

**Started:** 2026-12-11 10:03 EST.

**Revised remaining-work estimate (2026-12-11; low confidence):** 4 hours.
Covers owner review, resulting changes and closeout after canonical-model
validation. Review waits are additional calendar time; legacy-client resaves
remain the largest compatibility uncertainty.

## Goal and constraints

Give a contribution a real `storyIds` collection so multiple IDs from Digger
remain distinct throughout Coupling and can be read back without loss. Design
the behavior for no IDs, one ID, and multiple IDs, including ordering,
duplicates and empty values. Preserve existing contribution data and support
existing callers through a safe transition; decide and document the legacy
contract based on actual stored data and client usage, rather than assuming a
comma-delimited string can always be split safely.

## Feature Flow

Digger contribution `storyIds` → CLI contribution save/batch input → SDK and
GraphQL mutation → contribution command/model and repository → persisted IDs →
GraphQL query and SDK → CLI list/export and contribution UI/statistics. The
same IDs should survive a save and read; legacy scalar inputs and stored records
need a defined path into the collection. The card includes any changes needed
to existing consumers and presentation, as determined by the design.

## Plan and acceptance evidence

1. Promote the owner-approved story charts and contribution cards, then
   complete the whole-change review and closeout.
2. Demonstrate at the owning boundaries that empty, single and multiple IDs
   survive save and read, including IDs containing punctuation; cover legacy
   records and old callers, and any conflict/precedence behavior chosen in
   design. Exercise Digger-compatible CLI import/export and the affected
   statistics or display so that multiple IDs are neither collapsed nor lost.
   Run focused checks and the full suite, then complete the normal test, design
   and [closeout review](../context/WORK_CLOSEOUT.md).

## Execution Log

- The [contribution model](../../libraries/model/src/commonMain/kotlin/com/zegreatrob/coupling/model/Contribution.kt)
  and [GraphQL schema](../../server/src/jsMain/resources/schema.graphqls) expose
  a nullable scalar `story`. The CLI adaptation to Digger's
  `storyIds` joins IDs on input and wraps the scalar on output, which cannot
  round-trip multiple IDs as separate values. The
  [contribution data guidance](../context/ARCHITECTURE_CANONICAL.md#commit-subjects-and-contribution-data)
  describes releases containing commits from multiple stories.
- The CLI adaptation was committed in `e2ec9eb00`; the checkout was clean at
  the start of this work. It joins Digger IDs with `, ` on input and wraps the
  scalar in a single-element list on export. DynamoDB stores only `story`;
  the GraphQL input and output and SDK also carry only that scalar. A manually
  supplied CLI story can contain punctuation, so the persisted scalar alone
  does not establish whether a comma separates IDs or is part of one ID.
- The story chart currently splits scalar values on commas and uses substring
  matching for ranges. A collection-based chart needs exact ID membership and
  an explicit decision for legacy scalar records. Old GraphQL clients must
  continue to read and write `story`; a new client querying `storyIds` also
  needs a server that exposes that field. Check deployment and client support
  before finalizing the transition.
- Preserve the ordered list exactly, including duplicates and empty strings.
  When an input supplies `storyIds`, it takes precedence and the legacy `story`
  response is its comma-and-space joined representation. A missing list retains
  the scalar unchanged and exposes it as one ID, or no IDs for null; splitting
  ambiguous stored strings would invent boundaries. The list is stored separately
  so older readers can continue using `story`. The release workflow publishes
  the CLI after production deployment and updates contributions after release;
  independently installed newer clients require a server with the new field.
- Saves replace the full contribution. A legacy client that resaves an existing
  multi-ID contribution supplies only its scalar and therefore replaces the
  stored list with that opaque scalar. Existing clients can still write, but
  they cannot preserve distinct IDs when rewriting such a record; migrate those
  clients before relying on lossless updates.
- The save/read slice now carries the list through GraphQL, DynamoDB, the SDK
  and CLI import/export. The story graphs and contribution presentation still
  consume the scalar; update those next, with the new UI behavior behind the
  shared prerelease flag pending visual review.
- Story charts in prerelease use exact nonblank IDs, treating repeated IDs on
  one contribution once. Volume is split evenly across its distinct IDs; ease
  includes the contribution once per ID. The default view retains its prior
  calculation. Desktop and narrow baselines were captured with a comma inside
  an ID; the visual review also exposed duplicate legend entries and a stray
  internal `y` series, which the prerelease view must remove.
- Prerelease contribution cards show nonblank IDs on separate lines, preserving
  their order and duplicates. The existing narrow overview extends beyond the
  viewport; both the baseline and changed card require horizontal scrolling.
- Owner direction: use only the new collection in Coupling's internal models
  and operations. Legacy scalar support belongs at the deprecated GraphQL edge;
  old stored records are translated on repository read and the deprecated
  scalar input delegates to the ordinary full-state save. This supersedes the
  earlier coexistence of scalar and list in the core model and the proposed
  compatibility-specific save path.
- Story grouping now uses the canonical list in both feature states. The
  prerelease flag still controls the reviewed presentation changes, including
  the separate card rows, palette, legend and narrow chart sizing.
- Owner approved promotion and chose to retain equal division for now. The
  division was introduced in [279198d43](https://github.com/robertfmurdock/Coupling/commit/279198d43b7efadb78b43775316f36aba49dd906)
  alongside splitting comma-separated stories, before the percentage chart.
  Its commit message and available discussion do not state the reason. Keeping
  the stacked total equal to contribution volume is a plausible inference,
  not an established historical rationale or evidence of how work was divided.
- Promotion removes the last use of D3 `schemePaired` and its local binding;
  the story chart now uses `schemeCategory10` in the reviewed presentation.

## Visual evidence

[Story chart and card desktop and narrow captures](https://github.com/robertfmurdock/Coupling/issues/3525)
show the baseline and prerelease result. The final chart captures scroll to
include the legend; its baseline captures retain the initial page position.
