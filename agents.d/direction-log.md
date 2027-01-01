# Direction log

This log explains how RoB's product and collaboration decisions evolved.
The [owning guide](context/README.md#maintaining-guidance) holds the current rule.

For lasting direction, date the entry and describe what RoB saw or was
responding to. Quote his relevant words exactly, omitting private details.
Separate proposals from his response. Link the guide that reflects the
decision and identify any ideas still open or deferred. An aside creates no
commitment. When direction changes, link back to the earlier entry.

## 2027-01-01 — Reuse persistent containers

After the extra Caddy instance broke the master build, RoB asked to
“make agents bias toward using the persistent containers we're already
committed to”. The [local stack guide](context/TESTING_LOCAL_ENVIRONMENT.md#reuse-the-local-stack)
now makes reuse the default and explains when isolation is warranted.

## 2026-12-29 — Preserve regular portraits in build panels

After Dashboard rejected the image declaration for [CPL-139](work_completed/CPL-139-build-contributor-widget.md),
I offered initials for the preview. RoB chose “Open a Dashboard issue and keep regular portraits as a requirement”.
[Dashboard #135](https://github.com/robertfmurdock/ze-great-dashboard/issues/135)
tracks support. Keep the [shared card](context/PLAYBOOK_CODE_STYLE.md#visual-character)
and the player's normal portrait preferences.

## 2026-12-26 — Commit only push-ready increments

After I recommended holding the CPL-52 enforcement commit, RoB said
“ok please dont commit anythunt in the future that isnt safe to push. amend until this one is, or find a way to make incremental orogress safely”.
The [contribution protocol](../AGENTS.md#contribution-protocol) applies this
to every commit. Push and release authorization remain separate.

## 2026-12-25 — Reconsider isolation grades

In response to CPL-28's proposed traffic-light scores, RoB said
“we have to be careful about recommendations and judgement in this app, so reconsider the visualization with that and other documented philosophy in mind”.
Apply the [collaboration metrics guidance](context/PERSONA.md#collaboration-metrics-and-team-agency)
to the choice of observations as well as their labels. After seeing the
Partner history proposal, RoB said “seems reasonable to me. lets get it in - as a new visualization only available as prerelease, its low risk ti get a look at it”.
The [Statistics inventory](context/CONTRIBUTION_VISUALIZATIONS.md#statistics-page-separate-route)
records the scope. Promotion remains open.

## 2026-12-25 — Fit Current Pairs inside the supplied frame

After reviewing the laptop layout, RoB said “no scrolling, recommendation looks reasonable, cards should probably be different sizes based on the grid size available”
and “the widget should be flexible within the bounds provided”. Keep this
change in Coupling. The [widget guide](../client/widget/README.md) describes
the sizing. After reviewing the widget-only scope and how sizing works,
RoB said “brautifuo sounds great. ship it” and approved promotion on
[CPL-135](work_completed/CPL-135-team-board-current-pairs.md).

## 2026-12-22 — Configure shared components at the call site

While reviewing the pale backdrop behind Current Pairs, RoB said
“generally we should prefer configurabililty to css overrides in sub components”.
The [design guidance](context/PLAYBOOK_CODE_STYLE.md#design) captures this
preference. The widget selects a transparent group backdrop while the
regular page keeps the shared default.

## 2026-12-22 — Use the regular PlayerCard on Dashboard

When his Gravatar was missing from [CPL-135](work_completed/CPL-135-team-board-current-pairs.md),
RoB said “i want to use the player card with full feature in this widget”
and “this is another example of preoptimization cutting things way down too
early and adding complexity of dubious value”. He approved release with
normal avatar behavior. Follow the [shared implementation guidance](context/PLAYBOOK_CODE_STYLE.md#design)
before narrowing a component or duplicating its data mapping.

## 2026-12-22 — Promote the responsive Current Pairs widget

After reviewing the fixed-size cards, RoB said “long names look good now”
and approved promotion of the responsive layout and shared loading screen.
[The widget guide](../client/widget/README.md) describes what new packages
include. [CPL-135](work_completed/CPL-135-team-board-current-pairs.md) owns hosted adoption.

## 2026-12-22 — Kotlin first, including the widget

After seeing the widget's handwritten JavaScript query and refresh logic,
RoB said “this repository should be aggressively biased toward impl in
kotlin whenever possible” and questioned the separate client and state
conventions. [Design guidance](context/PLAYBOOK_CODE_STYLE.md#design)
applies this to implementation and tests across the repository.

## 2026-12-22 — Keep player cards fixed at each scale

In the CPL-131 preview a long name widened one card. RoB clarified that
“cards are fixed in structure and visible at various levels of scale. like
playing cards.” He also said “they should be the same card react widgets
that we're using everywhere else.” The [visual guidance](context/PLAYBOOK_CODE_STYLE.md#visual-character)
puts card geometry and label fitting with the shared component. The same
review requested Coupling's usual loading screen in the panel.

## 2026-12-22 — Use the build for Dashboard trials

After separate installation and browser prompts on CPL-131, RoB said
“no ad hoc scripts - again, we have solutions for this” and asked for
no more ad hoc approvals. Use [Gradle](context/GRADLE_PLAYBOOK.md) to resolve
Dashboard Tools and run the existing widget suite.

## 2026-12-21 — Promote the widget recovery dance

After reviewing the widget and shared portrait correction, RoB said
“ok you can promote this to release and close the card”.
[CPL-134](work_completed/CPL-134-party-access.md) removes the Coupling
flag from the widget dance and plain page recovery. The hosted board
upgrade remains with [CPL-135](work_completed/CPL-135-team-board-current-pairs.md).

## 2026-12-21 — Show limitations before working around them

After reviewing the widget’s duplicate pause control and embedded portraits,
RoB said “generally i want to see the limitations in practice so we can strategize on them together. by fixing the problem so early you deny me that opportunity”.
The [design guide](context/PLAYBOOK_CODE_STYLE.md#design) now asks agents
to show the limitation in context before choosing a workaround.

## 2026-12-21 — Dashboard controls and shared portraits

When the widget and Dashboard both showed a pause button, RoB said
“widgets should be able to respond to the dashboard local controls somehow,
and if they don't support it we should open issues about that stuff”.
[Dashboard #125](https://github.com/robertfmurdock/ze-great-dashboard/issues/125)
tracks the missing motion signal. Keep the accessible fallback until the
host can control the widget.

On finding embedded portraits in the widget bundle, RoB said “this should
work the same way as regular coupling”. The [widget guide](../client/widget/README.md)
describes using Coupling’s shared assets.

## 2026-12-21 — Widget recovery dance

Seeing plain text on the deployed board, RoB said “wait i thought the animation was *for* the widget”.
The [earlier promotion](#2026-12-21--promote-party-access-recovery) shipped
only the full-page dance. [CPL-134](work_completed/CPL-134-party-access.md) still
owes the embedded Current Pairs animation.

RoB added “i would never have even thiught the animatuon woukd be relevant to the regular current paurs page”.
He accepted moving the failure dance to the widget, keeping plain recovery
on the regular page and reviewing the widget in the Dashboard panel.
CPL-134 goes first. [CPL-131](work_completed/CPL-131-current-pairs-widget.md) owns
responsive presentation and [CPL-135](work_completed/CPL-135-team-board-current-pairs.md)
owns hosted adoption.

## 2026-12-21 — Promote party access recovery

After reviewing the running [CPL-134](work_completed/CPL-134-party-access.md)
implementation, RoB said “you can promote that. are we doing a good job of reusing our animation infra?”
This approves removing the gate for Current Pairs after the
[prerelease study](#2026-12-21--party-access-motion-study).

## 2026-12-21 — Party access motion study

After the [first study](#2026-12-21--party-access-failure), RoB said
“animation is kind of bad. i'd give it a few more spins and then make it more slightly fun and dramatic on failure”
and “maybe some ongoing twitching at the end just to keep it visually interesting”.
The revised [CPL-134](work_completed/CPL-134-party-access.md) study explores both.
After reviewing the revised study, RoB said “ok that one seems fun. we can put it into action”.
This approves implementation behind the prerelease flag.

## 2026-12-21 — Team board adoption

RoB asked “ok do we have a card for getting this board.yaml in the repo updated correctly so we can use it appropriately yet”.
I proposed a separate card for production pins, party selection, viewer
review, credentials and hosted verification. RoB replied “do it”.
[CPL-135](work_completed/CPL-135-team-board-current-pairs.md) owns hosted adoption.
[The earlier integration scope](#2026-12-21--current-pairs-integration-scope)
keeps the local trial and presentation work on CPL-131.

## 2026-12-21 — Current Pairs presentation

Reviewing the team slot and larger gallery example, RoB said
“the background of the cards should match the dashboard settings” and
“smaller widget panel availability shoud mean smaller cards - we have lots of pretty readable card size variations available”.
[CPL-131](work_completed/CPL-131-current-pairs-widget.md) keeps the current slot
for the next trial. The size thresholds remain open.

## 2026-12-21 — Party access failure

After reviewing the Current Pairs gallery, RoB said “we should write a card for a better 'no access to party' page - i'm currently imagining a variation on the page loading dancing card animation that emphasizes failure but that can be hashed out on the card”.
[CPL-134](work_completed/CPL-134-party-access.md) leaves the animation open for review.

## 2026-12-21 — Current Pairs integration scope

When requesting local evidence of the Dashboard access states, RoB said
“oh and open up 131 one again - i consider all of this part of it”.
Keep the upgrade, visual trial and remaining integration decisions on
[CPL-131](work_completed/CPL-131-current-pairs-widget.md) under the
[reopening guidance](context/WORK_CLOSEOUT.md#archived-cards-and-reopening).
The live board remains unconfigured pending an audience decision.
After seeing that empty and unavailable messages inherited white text on
white, RoB approved “Yes, fix it and capture before and after” for newly
built widget pages. The pinned live page stays unchanged.

## 2026-12-21 — Party Secret expiration

After the [CPL-130 prerelease review](work_completed/CPL-130-expiring-party-secrets.md),
RoB said “ok i approve promoting to release”. This approves removing the
Party Secrets expiration gate under the [contribution protocol](../AGENTS.md#contribution-protocol).

## 2026-12-21 — Endpoint deployment scope

The initial [CPL-133 plan](work_completed/CPL-133-ENDPOINT_DEPLOYMENT.md) offered
a stage selector. RoB said “i actually don't want to select the environment.
i can't imagine a situation where i wouldn't want / need to update them all”.
When I proposed sequential verification gates, RoB clarified “remember
these environments don't represent promotion”. Include every environment
in one run and preserve [independent configurations](context/ARCHITECTURE_CANONICAL.md#build-and-deployment).
CPL-133 proposes a combined approval with independent parallel updates.

## 2026-12-21 — Endpoint workflow credentials

For [CPL-133](work_completed/CPL-133-ENDPOINT_DEPLOYMENT.md), RoB asked for “an aws user that only that gh action and master has the permission to act as”
configured through CloudShell. The plan uses dedicated IAM roles with
short-lived credentials and maintainer-run setup under the
[cloud access rules](../AGENTS.md#commands-and-constraints).

## 2026-12-21 — Endpoint self-review

For [CPL-133](work_completed/CPL-133-ENDPOINT_DEPLOYMENT.md), RoB chose “Allow
self-approval after reviewing the preview”. Keep the required review
and let an eligible maintainer approve their own dispatch.

## 2026-12-21 — Default to all infrastructure

For [CPL-133](work_completed/CPL-133-ENDPOINT_DEPLOYMENT.md), RoB allowed a scope
selector but wants the default to include everything so neither group
falls behind. Use a dedicated, approval-gated administrator role for
updates to existing dashboard bootstrap stacks only. Keep routine
deployment separate.

## 2026-12-21 — Dashboard deployment ownership

RoB asked to move the CloudShell setup into CloudFormation and chose to
extend the existing bootstrap and automation permissions. “i think that we
only need two levels - an admin stack set and the normal deployment set”.
[CPL-135](work_completed/CPL-135-team-board-current-pairs.md) keeps secret provisioning
and IAM in bootstrap and uses the approved grant in normal deployment.

## 2026-12-21 — Dashboard grant ownership

RoB expected the widget approval in the existing admin CloudFormation and
wants fewer places to maintain operational settings. Keep the grant in
bootstrap and consume the deployed approval in ordinary deployments.
[Current Pairs](work_completed/CPL-135-team-board-current-pairs.md) needs no separate
GitHub environment variable.

## 2026-12-21 — Animation timing after a stall

RoB wants delayed frames to leave the rest of the animation on schedule.
For [FrameRunner](work_completed/CPL-136-frame-runner.md), show the frame
due now and skip obsolete steps so a backlog cannot postpone the reveal.

## 2026-12-22 — Routine Gradle approvals

RoB wants ordinary Gradle work to use the saved wrapper approval. Keep
[Gradle commands direct](context/AGENT_ENVIRONMENT.md#browser-tests-and-sandboxed-daemons)
so verification does not repeatedly interrupt him.
