# CPL-128 — Explore a Coupling current-pairs panel for ze-great-dashboard

**Work card protocol: 3**

## Time

**Started:** 2026-12-18 12:20 EST (local clock).

**Initial estimate (2026-12-18, low confidence):** 4 hours.

Covers contract review, a focused local browser experiment and a recommendation.
Assumes both checkouts and a test party are available. Local startup and sign-in
are the likely waits. The largest unknown is authorization inside the dashboard
frame. There is little comparable timing evidence.

## Goal and constraints

Decide how a team could see who is paired together on a shared dashboard and
see the next rotation without reloading the board. Explore a Coupling-owned,
read-only client that consumes Coupling GraphQL through the dashboard's
incubating whole-panel widget contract. End with a recommendation and the
smallest useful follow-up. Keep experiments temporary and leave both products
unchanged.

## Feature flow

Today the [current pairs page](../../client/src/commonMain/graphql/queries.graphql)
uses `currentPairsPageQuery`. Start with this narrower candidate selection and
check it against the page's display rules. The shared
[fragment](../../sdk/src/commonMain/graphql/fragments.graphql) also requests
emails and other details a shared display should omit.

```graphql
query DashboardPairs($partyId: PartyId!) {
  party(input: { partyId: $partyId }) {
    currentPairingSet { pairs { players { name } } }
  }
}
```

Proposed path to investigate, with authorization still open:

```text
Board operator selects a party and pins the Coupling module and policy
  → dashboard mounts render({ container, config, data, onData }) in its sandbox
  → widget obtains authorized access for that party and queries GraphQL
  → panel groups names as returned and refreshes when pairings change
```

The sibling checkout's `docs/widget-author.md` and `docs/remote-panel-design.md`
describe replacement renderers for HTTP values and pipeline status. Identify
what meaningful signal the host could monitor and how its status relates to
the widget's own reading. The host's polling callbacks alone cannot establish
that Coupling data is fresh.

## Acceptance evidence

- Show how a board operator would configure the panel, what viewers can see,
  and who grants and revokes access. Trace the credential lifetime and party
  boundary. Keep secrets out of public config and the published module.
- Record a sanitized observation from a real sandboxed board using test data,
  or the specific contract constraint that prevents the attempt. Check the
  declared `connect` origins, CORS for an opaque origin (`null`) and behavior
  without third-party cookies. A standalone preview cannot establish access.
- Compare direct GraphQL access with a host-supplied reading against the same
  criteria of party privacy, freshness and changes required in each repository.
  Recommend a path or explain the smallest missing capability. Distinguish
  observed results from proposed behavior for a rotation, no current set,
  a failed refresh and revoked access. Make clear when names disappear so
  obsolete pairs cannot look current.

## Plan

1. Record and commit the start time before substantial investigation.
2. Trace the current pairs page and authorization path alongside the dashboard's
   `boards/remote.yaml` example. Identify a candidate signal and access flow.
3. Exercise the uncertain boundary locally, then record the evidence, decision
   and first implementation slice with its owning repository here.

## Execution Log

- 2026-12-18 — The dashboard's `docs/remote-panels-initiative.md` names Coupling
  as a whole-panel example and leaves sign-in to the widget author. Start with
  access feasibility before investing in presentation.
