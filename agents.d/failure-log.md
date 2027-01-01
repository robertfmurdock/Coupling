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

## 2027-01-01 — Duplicated Caddy for a routine health check

The [CPL-140 smoke test](work_completed/CPL-140-reap-caddy-health-check-children.md)
started a second Caddy to repeat safe probes. Local checks passed, but
the [master build](https://github.com/robertfmurdock/Coupling/actions/runs/53156693341)
lost the container before inspection. Running it in the foreground with
CI's UID and GID of 1001 exposed a permission error creating
`/data/caddy/pki` on the anonymous volume. Local verification missed
that identity difference. Trying the probes on the running service first
would have avoided the extra storage and startup path. The smoke task now
[reuses the stack](context/TESTING_LOCAL_ENVIRONMENT.md#reuse-the-local-stack).

## 2026-12-29 — Missed the build transfer image restriction

I concluded [CPL-139](work_completed/CPL-139-build-contributor-widget.md) could use
the regular portrait path after verifying SHA selection and shared reads.
I applied the general request module image guidance to build transfers.
The published Dashboard 0.51.0 host rejected our first board with “Use a
build transfer module without external images.” Its upstream crew fixture
used text, so it never exercised the [transfer-specific restriction](https://github.com/robertfmurdock/ze-great-dashboard/blob/0.51.0/packages/shared/src/board-config.ts#L332).
Validating a transfer with the intended image declaration during planning
would have surfaced this before implementation. I raised the portrait
decision with RoB before committing a renderer.
[Dashboard #135](https://github.com/robertfmurdock/ze-great-dashboard/issues/135)
led to per-panel approval in 0.52.0. The [fixture](../client/widget/contributors.test.mjs)
now checks both approval states with the packaged manifest.

## 2026-12-26 — Committed CSP enforcement with unresolved compatibility risks

I committed enforcement after local checks passed despite missing Safari,
regional analytics and successful provider return coverage. When RoB asked
whether to push, I recommended holding the commit. The suite could only
prove the flows it exercised. An immediate push could have blocked required
resources for existing users. I amended the unpushed change to keep the
[CPL-52 policy](work/CPL-52-WEB_CSP_HARDENING_FOLLOWUP.md#plan) report-only
and added a response assertion against accidental enforcement. Applying the
[push decision](../AGENTS.md#contribution-protocol) before committing would
have kept this experiment out of the outgoing history.

## 2026-12-22 — Lost Gravatar on the team board

[CPL-131](work_completed/CPL-131-current-pairs-widget.md) restricted portraits
to GitHub to limit third-party requests. Keeping that restriction after
adopting PlayerCard meant the widget bypassed the regular avatar preferences.
Tests enforced the narrower contract and used GitHub examples. RoB saw
the missing Gravatar on the live board. [CPL-135](work_completed/CPL-135-team-board-current-pairs.md)
restores the shared rendering path and tests a roster Gravatar through
the packaged widget. Hosted verification needs the revised policy approval.

## 2026-12-22 — Overrode the shared card geometry

In the gated [CPL-131 preview](work_completed/CPL-131-current-pairs-widget.md) at
`a878511d9` I made card width depend on the label to keep long names
visible. RoB caught the different proportions in the captures. The test
only measured text bounds and missed 57 px and 116 px cards side by side.
The corrected preview scales groups, leaves the shared card in charge of
label fitting and checks both dimensions across players. Very long labels
can still be small. See [visual guidance](context/PLAYBOOK_CODE_STYLE.md#visual-character).

## 2026-12-22 — Dashboard trial outside the build

On [CPL-131](work_completed/CPL-131-current-pairs-widget.md) I requested a separate
npm install, then ran a temporary Playwright script after RoB directed me
to use the build. I checked how dependencies resolved but missed that the
existing widget test task could own the browser scenario too. That cost
extra approvals and left the first reproduction outside the suite. RoB
stopped the repeat run. I moved the check into the widget package tests
and used Gradle's Playwright setup and constrained Dashboard dependency.

## 2026-12-21 — Missed the Current Pairs widget dance

RoB requested a failure animation while reviewing [Dashboard access states](work_completed/CPL-131-current-pairs-widget.md#2026-12-21--make-status-messages-visible-in-new-widget-releases).
I framed [CPL-134](work_completed/CPL-134-party-access.md) around following a party
link in `6ba926d8f`, making the original widget optional. I found a real
full-page failure in `4eef485c6` and proposed keeping the widget’s neutral
copy and retry because a personal party list cannot repair a board grant.
That only explained why the widget should omit the link.

In `791f194eb` I replaced the scope decision with an instruction to leave
the widget unchanged. The [recorded feedback](direction-log.md#2026-12-21--party-access-motion-study)
approved the dance. It did not establish agreement to drop the widget.
I verified motion on the full page and promoted it in `514375411`.
Even when checking the actual 1.1.1083 widget I accepted a legible static
message. RoB caught the omission on the live board. I restored the widget
to the card. Replaying the original denied request inside the team slot
at design review would have exposed the gap. Implementation and review
there remain pending.

## 2026-12-21 — Current Pairs extended beyond the team board

For [CPL-131](work_completed/CPL-131-current-pairs-widget.md), I checked that a denied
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
