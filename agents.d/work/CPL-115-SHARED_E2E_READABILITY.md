# CPL-115 — Improve shared E2E scenario readability

**Work card protocol: 3**

## Time

**Initial estimate (2026-12-10; low confidence):** 1 day. Covers comparing
representative scenarios with their pre-sharing versions, small readability
improvements, guidance if the review yields a reusable principle, and full
validation. The main uncertainty is how many improvements remain worthwhile
after the user-facing read work in [CPL-113](../work_completed/CPL-113-USER_FACING_E2E_READS.md).

## Goal and constraints

Make shared E2E scenarios easy to understand as a description of user behavior,
including their setup and assertions. Compare the current tests with the
runner-specific tests they replaced: the original page vocabulary sometimes
made interactions concise, while the shared tests often expose accessible
controls and state more directly. Keep the current expression where it reads
better; do not restore page objects or add helpers merely for uniformity.
Preserve the scenarios' coverage and their execution through both runners.

## Feature Flow

Contributor reads a shared scenario → understands its setup, user actions,
and asserted outcome → follows a helper or runner adapter only when needed to
understand the behavior. WDIO and Playwright execute the same scenario.

## Plan and acceptance evidence

1. Compare representative shared player and party configuration scenarios and
   their helpers with the pre-sharing tests from CPL-104 and CPL-105. Identify
   concrete cases where the old domain vocabulary or the current direct control
   calls make the intent clearer. Include setup, waits and assertions in the
   comparison; record cases deliberately left as they are.
2. Make small behavior-preserving changes where the comparison demonstrates a
   clearer expression. Keep meaningful user actions and assertions visible;
   retain existing coverage and verify affected scenarios with both runners.
   [CPL-114](CPL-114-PARTY_LINK_ACCESSIBLE_NAMES.md) owns the party-link
   accessible-name improvement and is not a prerequisite for this review.
3. Review the resulting tests with the testing guidance and `$testmints`. Update
   the authoritative browser-testing guidance only if the examples establish a
   useful general principle. Run the full check and complete the normal closeout
   review. A finding that no additional helper improves a case is acceptable.

## Execution Log

- Follow-up to CPL-113: named-control reads improved many assertions, while
  some shared scenarios lost concise page vocabulary or still expose selectors
  and structured reads. Review actual examples rather than assume either style
  is always clearer.
