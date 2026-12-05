# CPL-86 — Reuse authenticated fixture ownership

**Work card protocol: 2**

## Goal and constraints

Carry forward the [CPL-62 calibration findings](../work_completed/CPL-62-AUTHENTICATED_PERFORMANCE_CALIBRATION.md).
Keep route readiness explicit and make safe fixture ownership reusable for
authenticated browser captures and future performance probes.

## Feature flow

A page reports when its route action is usable through the existing lifecycle
record and local export. A browser capture reserves a unique party ID, saves
the party using the existing SDK, prepares its named data and captures the
browser. Cleanup targets the owned ID even if the operation fails. Login and
fixture data remain with the caller.

## Evidence and slices

- Simplify the existing readiness callback and document cache control, export
  checks, and runner outcome handling. Preserve the lifecycle tests and payload.
- Move disposable-party ownership into browser test support. Exercise isolated
  IDs and cleanup with command doubles, then capture the existing overview and
  participation fixtures through their normal entry point.

## Execution log

- Both route callers signal readiness only after the action is usable. The
  existing failure and cancellation paths report the other terminal outcomes.
