# CPL-86 — Reuse authenticated fixture ownership

**Work card protocol: 2**

## Goal and constraints

Carry forward the [CPL-62 calibration findings](CPL-62-AUTHENTICATED_PERFORMANCE_CALIBRATION.md).
Keep route readiness explicit and make safe fixture ownership reusable for
authenticated browser captures and future performance probes.

## Feature flow

A page reports when its route action is usable through the existing lifecycle
record and local export. A browser capture reserves a unique party ID, saves
the party using the existing SDK, prepares its named data and captures the
browser. Cleanup targets the owned ID even if the operation fails. Login and
fixture data remain with the caller.

## Outcome

Route callers use `ready()` only after the action is usable. The route
record retains its existing fields and outcomes. The [performance guide](../../e2e/performance/README.md)
covers cache control, JSONL validation, partial sample retention and runner time
limits.

The overview and participation captures use `withDisposableParty`. Each call
reserves a unique party ID, saves it with the existing SDK and holds it through
screenshot capture. Fixture data and login remain in the capture caller.
The helper cleans up the owned ID on completion, failure or cancellation.

## Execution log

- Removed the unused false argument from route readiness. The separate
  failure and cancellation paths already report all non-ready outcomes.
- The fixed-ID capture behavior reused one party across overlapping runs and
  could delete a pre-existing party. The browser-support helper replaced
  fixed-ID resets for both contribution fixtures. The command-level tests
  exercise overlapping uses, failure and cancellation. The existing overview
  and participation entry points produced complete captures with their usual
  seeds and expected content.
