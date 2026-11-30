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

[CPL-50](CPL-50-PARTY_CONFIGURATION_BACKFILL.md) delivered a
fixed-watermark snapshot with atomic History/Core/checkpoint transactions and
deterministic source revision IDs. Its one-time importer is the starting point
for the repeatable catch-up delivered here.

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
result. A complete result permits the Core read and returns the usual party
record or null for an absent or deleted party. A missing or unsupported run, ownership rejection,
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

## Delivery Evidence

Local DynamoDB integration tests exercise the migration repository through
`PartyId.load()`. They assert canonical History and Core values, actor and
timestamp preservation, deletes and restoration, empty parties, and unchanged
legacy records. They also exercise pagination, an inclusive same-key comparison,
late revisions and missing older History, target-only History, Core conflicts,
checkpoint compatibility, rejected ownership, and replay after interrupted or
committed writes.

A load checks source content through its watermark, compares target History keys
in both directions, and checks Core against the latest bounded source revision.
A Core write checks the prior canonical fields as well as version, timestamp,
and run ownership. The prior revision is verified against both legacy and
History before its canonical fields authorize the write. Same-run retries
preserve durable progress, and another run cannot take over an existing
checkpoint. Structured events include the party scope, watermark, and progress
or outcome, with configuration payloads omitted.

## Remaining Scope

The comparison observes paginated reads through one watermark. Concurrent source
changes beyond that boundary can be caught on a later load. Rebuilding an older
missing History row retains the source-derived identity and canonical content,
and assigns a new import version. Existing rows retain their versions. A missing
revision at the checkpoint boundary leaves the load incomplete. Conflicting
target records are preserved for reviewed repair.

Application catalog selection remains legacy-backed. Fleet discovery, coordinated
dual writes, online freshness, migration catalog activation through
`ENABLE_PRERELEASE_FEATURES`, and target-only retirement remain future work.
The evidence is local and covers the checked party scope. Deployed-data parity
and execution were outside this card.
