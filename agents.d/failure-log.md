# Agent failure log

Record errors in agent judgment that materially changed the intended outcome,
bypassed a decision reserved for the owner or misrepresented what was
delivered or verified. Include corrected errors and work without a card.
Skip routine debugging, ordinary review fixes and changes of preference.

Date each entry and link sanitized evidence. Explain the intended outcome,
the decision and its impact, how the error surfaced and why earlier checks
missed it. Describe the correction, any remaining uncertainty and what would
have exposed the problem sooner. Update the entry as evidence changes.

Keep the incident here. Put any reusable rule in its
[owning document](context/README.md#maintaining-guidance) and link back to
the entry for context.

## 2026-12-21 — Current Pairs extended beyond the team board

For [CPL-131](work/CPL-131-current-pairs-widget.md), I checked that a denied
widget stayed blocked and overlooked the layout warning in the capture.
The four-row panel starting at row 10 overflowed the 12-row board.
RoB opened the warning on the live board. I reproduced it in Chromium
and verified that the [two-row correction](../deploy/dashboard/board.yaml)
in `4c47db38d` cleared it. Checking the warning count would have caught
the overflow. A visible denial alone does not establish room for cards.

## 2026-12-21 — Sandbox endpoint import rolled back

I recommended executing the [CPL-124](work_completed/CPL-124-PUBLIC_ENDPOINT_INFRASTRUCTURE.md)
import after checking the live properties, template validation and import
actions. I copied CloudFront's false default-certificate flag alongside the
ACM ARN. During stack tagging the distribution handler counted two certificate
selectors, rejected the update and triggered rollback. Neither validation
nor the change set exercised that handler. Checking the number of selector
keys before execution would have caught the error. The corrected
[template](../deploy/endpoints/sandbox.json) omits the flag and the
[runbook](../deploy/endpoints/README.md) checks for ACM alone. The retry reached
IMPORT_COMPLETE with unchanged routing and a successful sandbox smoke.
