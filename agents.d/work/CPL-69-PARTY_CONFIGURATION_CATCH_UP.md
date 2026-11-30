# CPL-69 — Repeatable Party Configuration Catch-up

**Work card protocol: 2**

## Goal and Constraints

Make the existing named-party configuration import repeatable after its first
snapshot completes. The repository operation catches up later legacy revisions and
compares the complete source history with imported history and current metadata,
including an empty source and deleted parties. Prove this behavior through the
migration party repository's `load()` before enabling it in the application.

Follow the [migration strategy](../../DYNAMODB_SCHEMA_MIGRATION_STRATEGY.md)
and [schema proposal](../../DYNAMODB_SCHEMA_PROPOSAL.md). Preserve legacy runtime
routing, GraphQL behavior, source records and existing snapshot progress. No
provisioning, deployed-data execution, IAM change, push or release is included.
One contributor owns each slice under
the [delivery protocol](../context/WORK_CHECKLIST.md).

Use the same import capability with the configured data namespace under the
[application configuration contract](../context/ARCHITECTURE_CANONICAL.md#build-and-deployment).
This capability is independent of `ENABLE_PRERELEASE_FEATURES`; later online
migration uses that flag for incubation, then becomes unconditional.

## Starting Point

[CPL-50](../work_completed/CPL-50-PARTY_CONFIGURATION_BACKFILL.md) delivered a
fixed-watermark snapshot with atomic History/Core/checkpoint transactions and
deterministic source revision IDs. `DynamoPartyConfigurationBackfill` returns
immediately for a completed checkpoint, rejects pre-existing target data on first
initialization, and ties progress to an active BACKFILLING run. It cannot currently
import later appends or prove parity after source changes.

The source is legacy `TRIBE`, keyed by party ID and canonical millisecond revision
timestamp. Deletes are revisions. Application clocks and possible same-key changes
mean the largest timestamp alone cannot establish completeness. Keep catch-up at
the repository boundary for reuse by the migration catalog. An explicit
operator entry point is outside this card.

## Feature Flow

A user opens a party to view its configuration. GraphQL `Query.party` exposes
the party, and `PartyResolver` dispatches `PartyQuery` when the client requests
its details. The application query calls `PartyId.load()`.

```mermaid
flowchart TD
    User["User opens a party"] --> GraphQL["GraphQL Query.party → PartyResolver"]
    GraphQL --> Query["PartyQuery"]
    Query -->|"PartyId.load() today"| Legacy["Party repository (legacy catalog)"]
    Legacy --> Tribe[("Legacy TRIBE revisions")]
    Query -.->|"PartyId.load() in a later migration phase"| Migration
    subgraph Repository["Party repository (future migration catalog)"]
        Migration["load()"] -->|"catch up before reading"| Backfill["Internal backfill"]
    end
    Migration -.->|"read party configuration"| Core[("Party Core")]
```

The dashed path is future application wiring. CPL-69 exercises the migration
party repository directly through `load()` in local DynamoDB integration tests.
Each load in that repository runs catch-up before reading Party Core. Set up
legacy revisions and migration state, call `load()`, then verify the result and
durable effects. Move the existing direct backfill tests to this boundary and
keep the catch-up function internal to the implementation.

The migration repository implements `PartyDetailsGet`, which is the existing
boundary behind `PartyId.load()`. It resolves the run from the configured
namespace's migration ledger. The ledger must be in BACKFILLING with a supported
schema and a nonblank active run ID. Loads use that ledger version for the
conditional writes. A party load does not start or take over a run.

The load reports the checked party and the watermark from the internal catch-up
result. A complete result permits the Core read and returns the usual party record or null for an
absent or deleted party. A missing or unsupported run, ownership rejection,
incomplete result, or conflict fails the migration load before it reads Core.
Fixtures seed the active run explicitly and use `PartyId.load()` to exercise
these rules. Application catalog selection continues to use the legacy repository.

```mermaid
sequenceDiagram
    participant Caller as Migration party repository load()
    participant Backfill as Internal party repository backfill
    participant Source as Legacy TRIBE
    participant Target as DynamoDB target and migration state

    Caller->>Target: Resolve active run from the configured namespace ledger
    Caller->>Backfill: Catch up party for the resolved run and ledger version
    Backfill->>Target: Load and validate checkpoint ownership
    Backfill->>Source: Read revisions through the invocation watermark
    Backfill->>Target: Read History and Core for comparison
    alt Conflicting content or unproven target ownership
        Backfill-->>Caller: Report conflict and checked boundary
    else Comparison can proceed
        opt Missing revision within proven import ownership
            Backfill->>Target: Conditionally import revision and advance progress atomically
            Note over Backfill,Target: A retry resumes from durable progress
        end
        Backfill-->>Caller: Return bounded complete or incomplete outcome
    end
    opt Catch-up is complete
        Caller->>Target: Read Party Core
    end
```

## Contract and Design

- Separate a completed snapshot boundary from permission to skip future checks.
  A subsequent invocation captures a new bounded source view and reuses durable
  progress without duplicating imported revisions. Completion describes that
  checked scope and boundary, not permanent freshness.
- Keep source identity, schema, run ownership and conditional ledger version checks
  authoritative. Preserve existing supported checkpoints; explicitly reject
  unsupported state without overwriting it. Define safe run completion/resumption
  and takeover semantics before allowing a different run to advance progress.
- Reread timestamp boundaries inclusively and deduplicate by the complete source
  key. Compare full named-party history to detect delayed older revisions and
  same-key content changes; do not introduce an arbitrary lateness guarantee.
  Within proven import ownership, use the latest revision in recorded legacy
  order for Core, including deletion. Insert older revisions by stable source
  identity and preserve existing History entries. History order comes from the
  source key. Preserve existing version values for compatibility and remove
  reliance on import count as the Core write guard.
- Preserve source timestamps, actors, deletion/restoration semantics and canonical
  values, including legacy defaults. Atomically couple each import effect to its
  durable progress. Retries after interruption or a lost response have the same
  observable result as uninterrupted execution.
- Report canonical content conflicts and target changes outside the import's
  proven ownership for reviewed repair. Do not overwrite them based on wall-clock
  comparison. Only demonstrably derived metadata may be rebuilt automatically.
- Return explicit complete, incomplete or conflict outcomes with the checked scope
  and boundary. Record bounded structured progress/outcome events without payloads
  or secrets, using existing logging. These outcomes do not promote the environment
  ledger, select target runtime reads or claim safety against concurrent legacy
  writers beyond the stated comparison boundary.

## Safe Slice Sequence

1. **Repeat a completed snapshot.** Extend the repository operation
   to reopen bounded work for the same party, including an initially
   empty source. Test later appends, unchanged reruns, delete/restoration, multiple
   pages, interruption/lost-response replay, competing workers, ownership changes
   and existing checkpoint compatibility. Expected red: completed checkpoints
   currently return without importing new revisions. Keep each transaction's
   effects and checkpoint advancement atomic. Independently useful for repeatable
   testing migration reads through the party repository while runtime remains
   legacy-backed.
2. **Reconcile complete named-party history.** Add full-scope comparison and safe
   missing-revision import, with explicit conflicts and boundary evidence. Test
   delayed older revisions, inclusive timestamp replay, same-key changed content,
   missing history despite newer metadata, empty/deleted sources, target conflicts,
   concurrent source changes and interruption during comparison. Expected red:
   incremental progress misses changes behind its watermark and cannot establish
   semantic parity. Reuse canonical mapping and deterministic identity. This
   slice independently establishes bounded reconciliation for one named party.

## Acceptance Evidence

- Local DynamoDB tests prove exact historical and current-state equality for the
  scenarios above, with preserved legacy data and no duplicate history on replay.
  Counts and checksums alone do not establish semantic equality.
- Repository tests through `load()` prove the observable handling of incomplete
  reconciliation, conflicts, and schema or ownership rejection, and verify
  preservation of existing snapshot progress.
- Existing catalog-selection tests continue to prove legacy routing. No checked-in
  migration enablement changes accompany this card.
- Local evidence covers the checked source scope and boundary. Deployed-data
  parity remains outside this card.

## Scope After Completion

Fleet discovery, other legacy sources, online read-triggered freshness, coordinated
dual writes, migration catalog activation through `ENABLE_PRERELEASE_FEATURES`
and target-only retirement remain later
outcomes. [CPL-48](../work_completed/CPL-48-DYNAMODB_MIGRATION_IAM.md) delivered
the scoped IAM implementation. No temporary AWS fixtures are required for local
implementation of this card.

## Current State

The migration repository resolves the active ledger run and runs catch-up on
each `PartyId.load()`. Complete loads return the Core record or null. Rejected
or incomplete loads and source conflicts fail before reading the Core record.
The local integration scenarios now exercise this boundary. The application
still selects the legacy repository.

Same-run catch-up reopens completed checkpoints for appends, including after
an empty snapshot. An unfinished invocation keeps its original watermark.
The durable checkpoint retains the cumulative count and last imported source key.

The repository compares source revisions through its completed watermark against
History. It imports missing older revisions in a ledger- and checkpoint-guarded
transaction and preserves Core. History stays in source timestamp order with
existing version values preserved. Core's guarded version is tracked separately
from the cumulative History count, with existing checkpoints using their count
as the starting Core version. A same-key content difference returns incomplete
with the conflicting source timestamp and preserves the imported revision.

Next: extend the load tests and reconciliation to cover target-only History
and Core parity, and verify the remaining acceptance scenarios before closeout.
