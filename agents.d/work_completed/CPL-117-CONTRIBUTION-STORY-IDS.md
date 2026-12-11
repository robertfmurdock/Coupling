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

**Completed:** approximately 2026-12-11 11:15 EST, when the approved promotion
was integrated on `master` (commit timestamp and local clock). Closeout review
followed that integration.

**Elapsed:** about 1 hour 12 minutes, including roughly 10 minutes awaiting
owner review. **Focused:** approximately 40–60 minutes, excluding unattended
builds and review waits. The three-day initial estimate was high: the existing
save operation and local integration fixtures covered the required boundaries,
and the owner chose to retain the existing contribution allocation convention.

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

## Outcome

Contributions retain ordered story IDs end to end, including duplicates,
empty strings and punctuation. Legacy GraphQL scalar fields are deprecated;
legacy stored scalars are read as one opaque ID. The approved presentation is
unconditional. Existing scalar-only clients need migration before they can
rewrite multi-ID contributions without replacing their list.

## Closeout review

**Component map.** The existing [CLI adapters](../../cli/src/commonMain/kotlin/com/zegreatrob/coupling/cli/party/ContributionInput.kt)
and [SDK save dispatcher](../../sdk/src/commonMain/kotlin/com/zegreatrob/coupling/sdk/SdkSaveContributionCommandDispatcher.kt)
carry Digger's list to the extended [GraphQL mutation](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/entity/contribution/SaveContributionResolver.kt).
The resolver translates deprecated scalar input into the same
[save command and model](../../libraries/model/src/commonMain/kotlin/com/zegreatrob/coupling/model/Contribution.kt),
and the existing [Dynamo repository](../../libraries/repository/dynamo/src/jsMain/kotlin/com/zegreatrob/coupling/repository/dynamo/DynamoContributionRepository.kt)
stores the list and translates old records on read. The existing
[GraphQL mapper](../../libraries/json/src/commonMain/kotlin/com/zegreatrob/coupling/json/ContributionMapper.kt)
derives the temporary scalar output from the list. The SDK and CLI export the
list; the [card](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/contribution/ContributionCard.kt),
[volume chart](../../client/components/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/contribution/StoryContributionGraph.kt)
and [ease chart](../../client/components/graphing/src/jsMain/kotlin/com/zegreatrob/coupling/client/components/graphing/contribution/StoryEaseGraph.kt)
consume it directly. The visual-evidence fixtures were extended for the two
reviewed views.

**Test walkthrough.** A Digger-compatible batch with a comma-containing ID
reaches the save command in
[`whenNoTagDateTimeCycleTimeWillBeNull`](../../cli/src/commonTest/kotlin/com/zegreatrob/coupling/cli/party/BatchContributionCLITest.kt),
and [`willReturnPartyContributionBatchAsJsonWhenJsonIsRequested`](../../cli/src/commonTest/kotlin/com/zegreatrob/coupling/cli/party/ListContributionCLITest.kt)
checks export. [`storyIdsSurviveSaveAndRead`](../../sdk/src/commonTest/kotlin/com/zegreatrob/coupling/sdk/SdkContributionTest.kt)
checks empty, single and repeated/punctuated lists across SDK, GraphQL and
storage. In the same file, `legacyGraphqlStoryDelegatesToCanonicalStoryIds`
checks scalar input/output and list precedence, including an explicit empty
list. [`readsLegacyRecordWithoutStoryIds`](../../libraries/repository/dynamo/src/jsTest/kotlin/com/zegreatrob/coupling/repository/dynamo/DynamoContributionRepositoryTest.kt)
checks an actual old record. The [card](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/contribution/ContributionCardTest.kt),
[volume](../../client/components/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/contribution/StoryContributionGraphTest.kt)
and [ease](../../client/components/graphing/src/jsTest/kotlin/com/zegreatrob/coupling/client/components/graphing/contribution/StoryEaseGraphTest.kt)
tests cover separate display, exact IDs and the retained allocation.

**Whole-change review.** Reviewed production ownership and boundary translation
against architecture and code style; the temporary GraphQL compatibility and
old-record read adapter remain intentional. Reviewed tests separately with
Testing and Testmints, strengthening the batch scenario and consolidating the
duplicate card scenario. Repeated Modern Web Guidance and reviewed desktop and
narrow captures in context; the existing narrow overview still overflows and
the existing charts do not offer an equivalent data table. The latter is an
accessibility limitation outside this card's multi-ID change. The full Gradle
check and visual fixture passed; no deployment or push is implied.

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
