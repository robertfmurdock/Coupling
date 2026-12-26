# Historical work-card timing evidence

This index is a Git milestone baseline, not a reconstruction of card duration.
It covers cards present before CPL-101. Times are commit timestamps rounded to
the nearest 15 minutes, with their recorded UTC offsets. First and last refer to
history order; the first card-file change can be planning, and the last can be
a later correction or move. Subject
matches identify commits mentioning one card ID; they can omit work or refer to
a card without implementing it. Inspect the commit before treating a milestone
as work. A single timestamp does not establish a duration.

The survey used `master` history and its local reflog, the available local
Codex and Claude session transcripts, and their prompt histories. Full session
transcripts available for this project cover roughly the end of November onward;
prompt histories extend further back but usually cannot show what happened
between requests. Search by card ID misses work requested without one. Inspect
the original context before treating a match as work, and treat missing records
as an evidence gap, not proof of inactivity.

The existing `./gradlew currentContributionData` task was also exercised on
2026-12-08. At that point it reported three CPL-101 commits since the previous
tag, with the first around 14:15 and last around 14:30 -05:00. Its current JSON
had no tag time or cycle-time field. Coupling's release action requests cycle
time from first commit to tag or save time, so this current contribution is a
useful release-level observation, not an actual focused duration or a complete
card interval. The contribution can change as more commits are added.

For every row, actual work start, completion and focused time are **unknown**
unless stronger evidence is recorded separately. Directly named requests were
searched across the available local session and prompt histories; requests that
omit a card ID need separate attribution. Archived accounts remain unchanged.

Completion requires the work to be integrated on `master`, and a push is a
separate milestone unless acceptance requires it. For the session-backed
closeout examples below, local `master` reflog entries corroborate the cited
closeout commits at approximately the stated times. The reflog is local and
expires; it does not prove a push. Card closeout may also follow earlier
integration, or later work may reopen the card. Treat these as measured
request-to-closeout intervals, not necessarily full card cycle times.

## Session-backed samples

- **CPL-98:** A local Codex session contains a request for the Markdown-link
  check around 09:10 -05:00 on 2026-12-08. The local `master` reflog records
  the implementation commit around 09:30, about 20 min later. A subsequent
  rebase rewrote the commit; this does not undo the earlier local integration.
  **Estimated focused time: roughly 5–10 min.** The session shows roughly
  10 min of Gradle execution and polling near the end, excluded as mostly
  waiting; the remaining session includes short breaks and other tool waits,
  so this is a coarse estimate of agent work, not a timed measure of either
  contributor's attention. Later push is not established. Source: session
  `01a255f7-346f-79f1-9f05-14db01d089d7` and local `master` reflog.
- **CPL-99:** The original Claude session
  `ce30c9a2-a1a1-4382-8d20-27e2b2ab914e` records a request to investigate the
  weekly cleanup job around 10:00 -05:00 on 2026-12-08 and authorization to
  proceed around 10:10. The local `master` reflog records the card closeout around
  13:25. Request to closeout is roughly 3¼ hours; this does not establish
  focused time or exclude overlapping work. A Codex session about another card
  mentions CPL-99 incidentally; that match alone does not establish attribution.
- **CPL-94:** Original Claude session
  `39e0a9ca-193d-493b-aebf-bea2bb072d68` records a work request around 19:50
  -05:00 on 2026-12-07; the first closeout commit is around 21:05, about 1¼
  hours later. A further request around 21:45 led to a reopened-card commit and
  work through at least the 21:55 implementation commit. There is an
  approximately half-hour gap between session messages around 20:30 and 21:00,
  ending in a background-task notification; its cause and any work outside the
  session are unknown. These
  intervals do not establish focused time or a final end for the reopened work.
- **CPL-75, CPL-76 and CPL-27:** Three Codex sessions each contain an explicit
  request to work on the named card followed by a recorded turn completion:
  approximately 15 min for CPL-75 (session
  `01a23d3b-5e56-7f50-9ec6-c2d98af0904a`, 2026-12-03 13:47–14:00 -05:00),
  10 min for CPL-76 (`01a23ede-a1cb-72b1-9ea6-9a3be53006ce`, 2026-12-03
  21:26–21:34), and an hour for CPL-27
  (`01a23efc-6a4a-7c31-bb20-2fb3be0f6b93`, 2026-12-03 22:00–22:59). These
  are individual agent-turn elapsed intervals, which may include waits. They
  are neither total card duration nor focused effort; work can continue in
  later turns or sessions. For CPL-75 the first
  [closeout commit](https://github.com/robertfmurdock/Coupling/commit/7067ce2d8)
  followed its request by about 15 min; later commits continued the work. For
  CPL-76, the [closeout commit](https://github.com/robertfmurdock/Coupling/commit/601a6c90c)
  followed its request by about 30 min. The session's first turn ended about
  10 min after the request and subsequent turns occurred before closeout; the
  intervening time and focused effort are not established by turn boundaries.
  CPL-27's [first closeout](https://github.com/robertfmurdock/Coupling/commit/b4d370636)
  followed its request by about 1¼ hours; further work followed the next day.
- **CPL-70:** Session `01a22d0c-feae-7d32-a7f5-45ba27a2ad3d` records a turn
  completing around 11:15 -05:00 on 2026-12-01 and another starting around
  14:50, a gap of about 3½ hours in that session. Git records CPL-70 commits
  during the gap, so this is not evidence that card work stopped. The session also has
  overlapping `task_started` events, so summing turn durations without resolving
  interruptions would double-count. Total focused time remains unknown.
- **CPL-69 and CPL-73:** The direct requests below precede commits that place
  the respective cards in `work_completed`: CPL-69's continuation request to
  [closeout](https://github.com/robertfmurdock/Coupling/commit/0e1d37c0d) is
  about 15 min on 2026-11-30, and CPL-73's request to
  [closeout](https://github.com/robertfmurdock/Coupling/commit/817e0426e) is
  about 15 min on 2026-12-02. These are observed request-to-commit intervals;
  earlier work, intervening waits and total focused time remain unknown.
- **CPL-77:** The direct request at 09:00 on 2026-12-03 to the
  [closeout commit](https://github.com/robertfmurdock/Coupling/commit/c8e63de6d)
  at 13:32 -05:00 spans about 4½ hours. The card was refined after that
  closeout; the interval is not total focused time.
- **CPL-62:** The 2026-12-04 16:23 -05:00 request was a request to continue
  existing work. The [closeout commit](https://github.com/robertfmurdock/Coupling/commit/16a1693e0)
  at 09:20 the next day follows about 17 hours later. The last card-ID
  subject match before midnight and the next match are about 9½ hours apart
  overnight. That is a gap in matching commits, not proof of inactivity: other
  work may be uncommitted, untagged or in another session. Focused time and the
  original start are unknown.
- **CPL-81 and CPL-85:** On 2026-12-04, the CPL-81 request at 14:19 -05:00
  preceded the [archive commit](https://github.com/robertfmurdock/Coupling/commit/2c7137c57)
  at 15:51 by about 1½ hours. The CPL-85 request at 18:05 preceded the
  [closeout commit](https://github.com/robertfmurdock/Coupling/commit/4f19f89da)
  at 19:53 by about 1¾ hours; subsequent commits changed CPL-85 again. Neither
  interval establishes the original start or focused effort.
- **CPL-89:** A request to continue the work at 10:52 on 2026-12-07 preceded
  its [closeout commit](https://github.com/robertfmurdock/Coupling/commit/a963b456a)
  at 10:56 -05:00 by about 5 min. This is only the final continuation, not
  the duration of the card.
- **CPL-74:** Codex session `01a2378e-fbd7-71d1-8978-3cd48f249743` records a
  request to work on the card at 2026-12-02 11:22 -05:00. The
  [closeout commit](https://github.com/robertfmurdock/Coupling/commit/b2c98343f)
  is at 16:23 on December 7, about 5 days 5 hours later. Card-ID subject matches
  include a gap from December 5 at 09:42 to December 7 at 15:16, but do not
  establish whether other work occurred in that period. The request need not be
  the first work, and focused time is unknown.
- **CPL-79:** Claude session `ed8373f1-b63d-4054-89ec-fe0eccc377f7` records
  a request at 18:30 on 2026-12-07; the card's first
  [archive commit](https://github.com/robertfmurdock/Coupling/commit/d0b943199)
  is at 18:51 -05:00, about 21 min later. Later commits continued the work and
  recorded release evidence. The interval does not establish focused effort.
- **CPL-21, CPL-65 and CPL-68:** Codex's local prompt history records requests
  on 2026-11-23, and the local `master` reflog records their closeout commits:
  roughly 5 min for [CPL-21](https://github.com/robertfmurdock/Coupling/commit/b553d5cbc),
  20 min for [CPL-65](https://github.com/robertfmurdock/Coupling/commit/fafed2acb),
  and 2½ hours for [CPL-68](https://github.com/robertfmurdock/Coupling/commit/528acaf62).
  The source session IDs are `01a20959-68ac-7532-949e-f67d5406d82a`,
  `01a20977-b4f8-7c02-b642-97791eff52f7`, and
  `01a20aa2-2b55-7492-b178-2cbeb4342a61`, respectively. The prompts do not
  establish that no earlier work was done, and focused time is unknown.
- **CPL-67:** Codex prompt history records a work request around noon on
  2026-11-24; the local `master` reflog records a closeout around 10:10 the
  next morning, roughly 22 hours later. Source session
  `01a20e7d-a560-73d0-bd3a-b480f5d69996`. The commit was subsequently rebased;
  the reflog preserves the first local integration. Earlier work, overnight
  activity and focused time are unknown.
- **CPL-24 and CPL-69:** Prompt history places a CPL-24 work request around
  13:00 on 2026-11-23; the first
  [archive commit](https://github.com/robertfmurdock/Coupling/commit/931c9b541)
  reached local `master` about 25 min later, and later commits continued the
  work. CPL-69 has an earlier work request around 10:45 on 2026-11-25, about
  five days before the closeout noted above, with at least one continuation.
  Sources are sessions `01a2098f-8bfc-7221-b2a8-41f1e0ca769c` and
  `01a21352-8b61-7872-887b-da5fe3264328`. These intervals include unknown
  waits and do not establish focused time.

Some imported transcripts assign their import time to multiple historical
messages. Inspect timestamps and provenance before using a session as timing
evidence; neither a card-ID text match nor a whole-session span establishes
that work was active throughout.

## Direct requests in local sessions

These timestamped requests explicitly name a card and ask to start or continue
work. They help locate relevant evidence, but may be resumptions and do not by
themselves establish when work began or finished. Times are UTC. The search
covered available Codex and Claude project session files; it excluded imported
Codex messages with multiple user messages stamped in the same second. It is
not exhaustive: requests can describe a task without naming its card, as the
CPL-98 and CPL-99 samples demonstrate. Session IDs identify local records;
session contents are not published here. The earlier Codex prompt history was
also consulted for the CPL-21, CPL-24, CPL-65, CPL-67, CPL-68 and CPL-69
samples above; full session transcripts were not available for those requests.

| Card | Request timestamp | Source | Session ID |
| --- | --- | --- | --- |
| CPL-27 | 2026-12-04 03:00 | Codex | `01a23efc-6a4a-7c31-bb20-2fb3be0f6b93` |
| CPL-27 | 2026-12-04 16:12 | Claude | `9c79485b-f4b3-48d4-9ba1-26bf2ed8d2d9` |
| CPL-62 | 2026-12-04 21:23 | Codex | `01a242f0-c8a8-7ca0-84fe-273d9eeb91eb` |
| CPL-69 | 2026-11-30 15:22 | Codex | `01a22d0c-feae-7d32-a7f5-45ba27a2ad3d` |
| CPL-73 | 2026-12-02 14:57 | Codex | `01a23742-d4a1-7312-bc1f-502d129dca18` |
| CPL-75 | 2026-12-03 18:47 | Codex | `01a23d3b-5e56-7f50-9ec6-c2d98af0904a` |
| CPL-76 | 2026-12-04 02:26 | Codex | `01a23ede-a1cb-72b1-9ea6-9a3be53006ce` |
| CPL-77 | 2026-12-03 14:00 | Codex | `01a23c34-6b5f-7333-aea8-499a49b1f5a6` |
| CPL-81 | 2026-12-04 19:19 | Codex | `01a2427f-70c8-75b1-ad1b-d0dd2da26d0c` |
| CPL-85 | 2026-12-04 23:05 | Claude | `9687fb23-ce90-47ac-babd-63fa832d7af8` |
| CPL-89 | 2026-12-07 15:52 | Codex | `01a25117-17e0-7250-a0d9-9e944cedd5e9` |
| CPL-93 | 2026-12-08 14:38 | Codex | `01a25616-52da-7a33-9f19-0f8c5e5a3fba` |
| CPL-94 | 2026-12-08 00:48 | Claude | `39e0a9ca-193d-493b-aebf-bea2bb072d68` |

## Git milestone index

| Card | State | First card-file commit | Last card-file commit | First–last subject match |
| --- | --- | --- | --- | --- |
| [CPL-1](../work_completed/CPL-1-TEST_LOG_ANALYSIS_TASK_DONE.md) | archived | [~2026-03-07 00:15 -0500](https://github.com/robertfmurdock/Coupling/commit/ad8de5004) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-2](../work_completed/CPL-2-TEST_COMMAND_PERFORMANCE_TASK_DONE.md) | archived | [~2026-04-23 23:30 -0400](https://github.com/robertfmurdock/Coupling/commit/5d93a18ae) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-3](../work_completed/CPL-3-TESTMINTS_E2E_LOGGING_TASK_DONE.md) | archived | [~2026-04-24 22:15 -0400](https://github.com/robertfmurdock/Coupling/commit/c0b54dc7b) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-4](../work_completed/CPL-4-TEST_COMMAND_TEST_ATTRIBUTION_TASK_DONE.md) | archived | [~2026-04-24 22:15 -0400](https://github.com/robertfmurdock/Coupling/commit/c0b54dc7b) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-5](../work/CPL-5-TEST_SUITE_PERFORMANCE_IMPROVEMENT_TASK.md) | active | [~2026-04-24 22:15 -0400](https://github.com/robertfmurdock/Coupling/commit/c0b54dc7b) | [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/92ce01ce9) | unknown |
| [CPL-6](../work_completed/CPL-6-AI_AGENT_CONTEXT_ROLLOUT_TASK_DONE.md) | archived | [~2026-05-16 17:00 -0400](https://github.com/robertfmurdock/Coupling/commit/d1f93ca9a) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-7](../work_completed/CPL-7-WEEKLY_LLM_CLEANUP_PR_TASK_DONE.md) | archived | [~2026-05-16 20:45 -0400](https://github.com/robertfmurdock/Coupling/commit/f2d267be3) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-8](../work_completed/CPL-8-MAIN_WORKFLOW_PULL_REQUEST_TRIGGER_TASK.md) | archived | [~2026-05-17 01:00 -0400](https://github.com/robertfmurdock/Coupling/commit/5a5621ef6) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-9](../work_completed/CPL-9-WEEKLY_CLEANUP_AGENT_IMPROVEMENT_TASK.md) | archived | [~2026-05-17 12:15 -0400](https://github.com/robertfmurdock/Coupling/commit/17318169f) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-10](../work_completed/CPL-10-CLEANUP_STRATEGY_TEST_GROOMING_TASK.md) | archived | [~2026-05-17 15:30 -0400](https://github.com/robertfmurdock/Coupling/commit/9e570224f) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-11](../work_completed/CPL-11-WEEKLY_CLEANUP_AGENT_LOG_CAPTURE_TASK.md) | archived | [~2026-05-17 18:30 -0400](https://github.com/robertfmurdock/Coupling/commit/fad0899cf) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-12](../work_completed/CPL-12-CHROME_E2E_SLEEP_WAKE_INVESTIGATION.md) | archived | [~2026-05-18 18:00 -0400](https://github.com/robertfmurdock/Coupling/commit/f2e3cbdfe) | [~2026-11-23 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/4a7c7ee62) | unknown |
| [CPL-13](../work_completed/CPL-13-AGENT_CONTEXT_TEMPLATE_DEDUPLICATION_CARD.md) | archived | [~2026-05-18 19:30 -0400](https://github.com/robertfmurdock/Coupling/commit/3bb9fc4f9) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-14](../work_completed/CPL-14-AGENT_BOOTSTRAP_RESTART_MECHANISM.md) | archived | [~2026-05-18 19:45 -0400](https://github.com/robertfmurdock/Coupling/commit/ac751b9b3) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-15](../work_completed/CPL-15-ROOT_GRADLE_CLEANUP_TASK.md) | archived | [~2026-05-18 19:45 -0400](https://github.com/robertfmurdock/Coupling/commit/ac751b9b3) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-16](../work_completed/CPL-16-GRADLE_PLUGIN_QUALITY_IMPROVEMENT_TASK.md) | archived | [~2026-05-18 20:30 -0400](https://github.com/robertfmurdock/Coupling/commit/f8eeaed64) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-17](../work_completed/CPL-17-GRADLE_PLUGIN_AUDIT.md) | archived | [~2026-05-18 20:45 -0400](https://github.com/robertfmurdock/Coupling/commit/026f01350) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-18](../work_completed/CPL-18-ORGANIZE_GRADLE_PLUGIN_STRUCTURE.md) | archived | [~2026-05-18 21:15 -0400](https://github.com/robertfmurdock/Coupling/commit/e98a3e8e0) | [~2026-11-23 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/4a7c7ee62) | unknown |
| [CPL-19](../work_completed/CPL-19-REFACTOR_JSON_LOGGING_TEST_LISTENER.md) | archived | [~2026-05-18 21:15 -0400](https://github.com/robertfmurdock/Coupling/commit/e98a3e8e0) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-20](../work_completed/CPL-20-FIX_GRADLE_CONFIG_CACHE_ISSUES.md) | archived | [~2026-05-18 22:00 -0400](https://github.com/robertfmurdock/Coupling/commit/13d001368) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-21](../work_completed/CPL-21-MIGRATE_TO_ARTIFACT_BASED_DEPENDENCIES.md) | archived | [~2026-05-18 22:15 -0400](https://github.com/robertfmurdock/Coupling/commit/3031e0047) | [~2026-11-23 12:30 -0500](https://github.com/robertfmurdock/Coupling/commit/84f2bf5f0) | [~2026-11-23 12:00 -0500](https://github.com/robertfmurdock/Coupling/commit/7d08af61c) → [~2026-11-23 12:00 -0500](https://github.com/robertfmurdock/Coupling/commit/b553d5cbc) |
| [CPL-22](../work/CPL-22-viz-contribution-velocity-trend.md) | active | [~2026-05-26 20:15 -0400](https://github.com/robertfmurdock/Coupling/commit/358b048c0) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-23](../work_completed/CPL-23-viz-enhance-contribution-overview.md) | archived | [~2026-11-20 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/d9a20881e) | [~2026-11-20 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/d9a20881e) | [~2026-11-20 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/159feab55) → [~2026-11-20 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/d9a20881e) |
| [CPL-24](../work_completed/CPL-24-viz-enhance-pair-heatmap.md) | archived | [~2026-05-26 20:15 -0400](https://github.com/robertfmurdock/Coupling/commit/358b048c0) | [~2026-11-23 16:45 -0500](https://github.com/robertfmurdock/Coupling/commit/85030a2a8) | [~2026-11-23 13:15 -0500](https://github.com/robertfmurdock/Coupling/commit/8f4974a24) → [~2026-11-23 16:45 -0500](https://github.com/robertfmurdock/Coupling/commit/85030a2a8) |
| [CPL-25](../work/CPL-25-viz-pair-strength-network.md) | active | [~2026-05-26 20:15 -0400](https://github.com/robertfmurdock/Coupling/commit/358b048c0) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-26](../work/CPL-26-viz-pairing-diversity-score.md) | active | [~2026-05-26 20:15 -0400](https://github.com/robertfmurdock/Coupling/commit/358b048c0) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-27](../work_completed/CPL-27-viz-player-contribution-balance.md) | archived | [~2026-05-26 20:15 -0400](https://github.com/robertfmurdock/Coupling/commit/358b048c0) | [~2026-12-07 21:15 -0500](https://github.com/robertfmurdock/Coupling/commit/7dbaa4f33) | [~2026-11-23 17:15 -0500](https://github.com/robertfmurdock/Coupling/commit/ff80111d1) → [~2026-12-04 12:00 -0500](https://github.com/robertfmurdock/Coupling/commit/ade7e9c4c) |
| [CPL-28](../work_completed/CPL-28-viz-player-isolation-risk.md) | active | [~2026-05-26 20:15 -0400](https://github.com/robertfmurdock/Coupling/commit/358b048c0) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-29](../work_completed/CPL-29-01_CDN_LOOKUP_STANDALONE_WALKING_SKELETON.md) | archived | [~2026-07-25 10:00 -0400](https://github.com/robertfmurdock/Coupling/commit/121c6a2fd) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-30](../work_completed/CPL-30-02_CDN_LOOKUP_RELIABLE_PACKAGE_RESOLUTION.md) | archived | [~2026-07-25 10:15 -0400](https://github.com/robertfmurdock/Coupling/commit/d73d863aa) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-31](../work_completed/CPL-31-03_CDN_LOOKUP_PROVIDER_BOUNDARY.md) | archived | [~2026-07-25 10:15 -0400](https://github.com/robertfmurdock/Coupling/commit/d73d863aa) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-32](../work_completed/CPL-32-04_CDN_LOOKUP_PUBLIC_CLI_UX.md) | archived | [~2026-07-25 10:30 -0400](https://github.com/robertfmurdock/Coupling/commit/769ba6388) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-33](../work_completed/CPL-33-05_CDN_LOOKUP_COUPLING_MIGRATION_AND_RELEASE.md) | active | [~2026-07-25 09:45 -0400](https://github.com/robertfmurdock/Coupling/commit/922a4594f) | [~2026-12-07 15:15 -0500](https://github.com/robertfmurdock/Coupling/commit/787907a3c) | [~2026-12-07 15:15 -0500](https://github.com/robertfmurdock/Coupling/commit/787907a3c) (one match) |
| [CPL-34](../work_completed/CPL-34-STANDALONE_CDN_LOOKUP_NPM_TOOL.md) | archived | [~2026-07-25 09:45 -0400](https://github.com/robertfmurdock/Coupling/commit/922a4594f) | [~2026-11-23 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/4a7c7ee62) | unknown |
| [CPL-35](../work_completed/CPL-35-ZE_GREAT_TEAM_DASHBOARD_BUCKET_ISOLATION.md) | archived | [~2026-08-21 10:00 -0400](https://github.com/robertfmurdock/Coupling/commit/4f2b6f457) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-36](../work_completed/CPL-36-ZE_GREAT_TEAM_DASHBOARD_DEPLOYMENT.md) | archived | [~2026-08-21 10:00 -0400](https://github.com/robertfmurdock/Coupling/commit/4f2b6f457) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-37](../work_completed/CPL-37-ZE_GREAT_TEAM_DASHBOARD_DEPLOYMENT_GATE.md) | archived | [~2026-08-21 10:00 -0400](https://github.com/robertfmurdock/Coupling/commit/4f2b6f457) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-38](../work_completed/CPL-38-ZE_GREAT_TEAM_DASHBOARD_VERSION_SOURCE.md) | archived | [~2026-08-21 10:00 -0400](https://github.com/robertfmurdock/Coupling/commit/4f2b6f457) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-39](../work_completed/CPL-39-ZE_GREAT_TEAM_DASHBOARD_WORKFLOW_DEFERRED.md) | archived | [~2026-08-21 10:00 -0400](https://github.com/robertfmurdock/Coupling/commit/4f2b6f457) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-40](../work_completed/CPL-40-ZE_GREAT_TEAM_DASHBOARD_CONSUMER_BOOTSTRAP_ENABLEMENT.md) | archived | [~2026-08-21 14:30 -0400](https://github.com/robertfmurdock/Coupling/commit/b4a0c596b) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-41](../work_completed/CPL-41-DASHBOARD_DEPLOY_ROLE_SSM_BOUNDARY.md) | archived | [~2026-08-21 15:00 -0400](https://github.com/robertfmurdock/Coupling/commit/eede0a79d) | [~2026-11-23 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/4a7c7ee62) | unknown |
| [CPL-42](../work_completed/CPL-42-compact-dashboard-releases.md) | archived | [~2026-09-05 11:45 -0400](https://github.com/robertfmurdock/Coupling/commit/79e4da292) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-43](../work_completed/CPL-43-TARGET_PARTY_CONFIGURATION_HARDENING.md) | archived | [~2026-10-29 23:30 -0400](https://github.com/robertfmurdock/Coupling/commit/2ae62845d) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-44](../work_completed/CPL-44-STREAMLINE_AGENT_GUIDANCE.md) | archived | [~2026-10-30 10:15 -0400](https://github.com/robertfmurdock/Coupling/commit/aa869313a) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-45](../work_completed/CPL-45-E2E_PASSWORD_SSM.md) | archived | [~2026-10-30 10:45 -0400](https://github.com/robertfmurdock/Coupling/commit/f8d0cd1bd) | [~2026-11-23 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/4a7c7ee62) | unknown |
| [CPL-46](../work_completed/CPL-46-TARGET_LEDGER_SCHEMA_COMPATIBILITY.md) | archived | [~2026-10-31 14:00 -0400](https://github.com/robertfmurdock/Coupling/commit/d1f118883) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-47](../work_completed/CPL-47-SECURITY_CRITICAL_HIGH_REMEDIATION.md) | archived | [~2026-10-30 15:30 -0400](https://github.com/robertfmurdock/Coupling/commit/c176bffdd) | [~2026-11-24 09:15 -0500](https://github.com/robertfmurdock/Coupling/commit/d456fb7ee) | unknown |
| [CPL-48](../work_completed/CPL-48-DYNAMODB_MIGRATION_IAM.md) | archived | [~2026-10-31 12:00 -0400](https://github.com/robertfmurdock/Coupling/commit/055374e8c) | [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/92ce01ce9) | [~2026-11-24 09:00 -0500](https://github.com/robertfmurdock/Coupling/commit/604eaa127) (one match) |
| [CPL-49](../work_completed/CPL-49-E2E_BROWSER_FAILURE_DIAGNOSTICS.md) | archived | [~2026-11-02 08:30 -0500](https://github.com/robertfmurdock/Coupling/commit/a6bda28bb) | [~2026-11-20 12:00 -0500](https://github.com/robertfmurdock/Coupling/commit/60c09477d) | unknown |
| [CPL-50](../work_completed/CPL-50-PARTY_CONFIGURATION_BACKFILL.md) | archived | [~2026-11-08 08:15 -0500](https://github.com/robertfmurdock/Coupling/commit/905905afd) | [~2026-11-30 10:45 -0500](https://github.com/robertfmurdock/Coupling/commit/0e1d37c0d) | unknown |
| [CPL-51](../work_completed/CPL-51-WEB_BEST_PRACTICES_REVIEW_REMEDIATION.md) | archived | [~2026-11-17 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/d2c099d14) | [~2026-12-05 09:15 -0500](https://github.com/robertfmurdock/Coupling/commit/16a1693e0) | unknown |
| [CPL-52](../work/CPL-52-WEB_CSP_HARDENING_FOLLOWUP.md) | active | [~2026-11-18 10:15 -0500](https://github.com/robertfmurdock/Coupling/commit/45faeace7) | [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/92ce01ce9) | unknown |
| [CPL-53](../work_completed/CPL-53-WEB_ACCESSIBILITY_AUDIT_FOLLOWUP.md) | archived | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/aca73783d) | [~2026-11-30 11:15 -0500](https://github.com/robertfmurdock/Coupling/commit/4c576f21c) | unknown |
| [CPL-54](../work_completed/CPL-54-WEB_PERFORMANCE_MEASUREMENT_FOLLOWUP.md) | archived | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/b54189dd7) | [~2026-12-05 09:15 -0500](https://github.com/robertfmurdock/Coupling/commit/16a1693e0) | unknown |
| [CPL-55](../work_completed/CPL-55-WEB_KEYBOARD_UX_REFINEMENT.md) | archived | [~2026-11-18 10:15 -0500](https://github.com/robertfmurdock/Coupling/commit/c8c640f9c) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-56](../work_completed/CPL-56-WEB_ACCESSIBLE_DATA_AND_REFLOW_FOLLOWUP.md) | archived | [~2026-11-30 11:15 -0500](https://github.com/robertfmurdock/Coupling/commit/4c576f21c) | [~2026-11-30 11:15 -0500](https://github.com/robertfmurdock/Coupling/commit/4c576f21c) | [~2026-11-30 11:15 -0500](https://github.com/robertfmurdock/Coupling/commit/4c576f21c) (one match) |
| [CPL-57](../work_completed/CPL-57-WEB_CONTRIBUTOR_POPOVER_FOLLOWUP.md) | archived | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/ebcb36ee8) | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/bcdbede5b) | unknown |
| [CPL-58](../work_completed/CPL-58-WEB_PAIRING_KEYBOARD_FOLLOWUP.md) | archived | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/ebcb36ee8) | [~2026-11-20 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/aa03c16fd) | [~2026-11-20 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/aa03c16fd) (one match) |
| [CPL-59](../work_completed/CPL-59-WEB_ROUTE_TITLES_FOLLOWUP.md) | archived | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/0e7fa8636) | [~2026-11-30 11:15 -0500](https://github.com/robertfmurdock/Coupling/commit/4c576f21c) | unknown |
| [CPL-60](../work_completed/CPL-60-WEB_GENERAL_HEADER_SEMANTICS_FOLLOWUP.md) | archived | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/ad338e7a6) | [~2026-11-30 11:15 -0500](https://github.com/robertfmurdock/Coupling/commit/4c576f21c) | unknown |
| [CPL-61](../work_completed/CPL-61-EDITOR_TEXT_CONTRAST.md) | archived | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/6921cb56a) | [~2026-11-30 11:15 -0500](https://github.com/robertfmurdock/Coupling/commit/4c576f21c) | unknown |
| [CPL-62](../work_completed/CPL-62-AUTHENTICATED_PERFORMANCE_CALIBRATION.md) | archived | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/b54189dd7) | [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/92ce01ce9) | [~2026-12-04 17:00 -0500](https://github.com/robertfmurdock/Coupling/commit/32aa5a57c) → [~2026-12-05 09:15 -0500](https://github.com/robertfmurdock/Coupling/commit/16a1693e0) |
| [CPL-63](../work_completed/CPL-63-ROUTE_SCOPED_CDN_LOADING.md) | archived | [~2026-11-19 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/09f2da229) | [~2026-12-05 09:15 -0500](https://github.com/robertfmurdock/Coupling/commit/16a1693e0) | unknown |
| [CPL-64](../work_completed/CPL-64-VISUAL_EVIDENCE_CAPTURE.md) | archived | [~2026-11-20 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/b42e303db) | [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/99a8f3022) | [~2026-11-20 11:30 -0500](https://github.com/robertfmurdock/Coupling/commit/48f017aeb) (one match) |
| [CPL-65](../work_completed/CPL-65-SDK_PASSWORDS_FROM_AWS_SSM.md) | archived | [~2026-11-23 12:45 -0500](https://github.com/robertfmurdock/Coupling/commit/fafed2acb) | [~2026-12-07 21:15 -0500](https://github.com/robertfmurdock/Coupling/commit/7dbaa4f33) | [~2026-11-23 12:45 -0500](https://github.com/robertfmurdock/Coupling/commit/fafed2acb) (one match) |
| [CPL-66](../work_completed/CPL-66-APPLICATION_LOG_PERFORMANCE_OBSERVABILITY.md) | archived | [~2026-12-07 15:00 -0500](https://github.com/robertfmurdock/Coupling/commit/f77848ac5) | [~2026-12-07 15:00 -0500](https://github.com/robertfmurdock/Coupling/commit/361c4a67d) | [~2026-11-30 11:45 -0500](https://github.com/robertfmurdock/Coupling/commit/5032c4440) → [~2026-12-07 15:00 -0500](https://github.com/robertfmurdock/Coupling/commit/f77848ac5) |
| [CPL-67](../work_completed/CPL-67-RECOVERABLE_CLIENT_LOG_HISTORY.md) | archived | [~2026-11-23 11:15 -0500](https://github.com/robertfmurdock/Coupling/commit/d21ad4561) | [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/92ce01ce9) | [~2026-11-24 14:30 -0500](https://github.com/robertfmurdock/Coupling/commit/edde8d389) → [~2026-11-25 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/160c5e9e8) |
| [CPL-68](../work_completed/CPL-68-CLI_SKIP_UNCHANGED_NPM_PUBLICATION.md) | archived | [~2026-11-23 12:30 -0500](https://github.com/robertfmurdock/Coupling/commit/5cb472a7e) | [~2026-11-24 08:15 -0500](https://github.com/robertfmurdock/Coupling/commit/dc51654eb) | [~2026-11-23 20:45 -0500](https://github.com/robertfmurdock/Coupling/commit/528acaf62) → [~2026-11-24 08:15 -0500](https://github.com/robertfmurdock/Coupling/commit/dc51654eb) |
| [CPL-69](../work_completed/CPL-69-PARTY_CONFIGURATION_CATCH_UP.md) | archived | [~2026-11-24 09:00 -0500](https://github.com/robertfmurdock/Coupling/commit/f1332a6e2) | [~2026-11-30 10:45 -0500](https://github.com/robertfmurdock/Coupling/commit/0e1d37c0d) | [~2026-11-25 10:45 -0500](https://github.com/robertfmurdock/Coupling/commit/30ad0b9bb) → [~2026-11-30 10:45 -0500](https://github.com/robertfmurdock/Coupling/commit/fdb65a958) |
| [CPL-70](../work_completed/CPL-70-EXPRESS_WEBSOCKET_LOCAL_RUNNER.md) | archived | [~2026-11-30 13:45 -0500](https://github.com/robertfmurdock/Coupling/commit/9590ad6c1) | [~2026-12-07 21:15 -0500](https://github.com/robertfmurdock/Coupling/commit/7dbaa4f33) | [~2026-12-01 10:45 -0500](https://github.com/robertfmurdock/Coupling/commit/de5c2cfc8) → [~2026-12-01 17:15 -0500](https://github.com/robertfmurdock/Coupling/commit/b3854c028) |
| [CPL-71](../work_completed/CPL-71-MIGRATE_REACT_POPPER_TO_FLOATING_UI.md) | archived | [~2026-12-01 10:00 -0500](https://github.com/robertfmurdock/Coupling/commit/f2671106e) | [~2026-12-03 17:30 -0500](https://github.com/robertfmurdock/Coupling/commit/29f5d2ca7) | [~2026-12-03 15:45 -0500](https://github.com/robertfmurdock/Coupling/commit/1abe9381b) → [~2026-12-03 17:30 -0500](https://github.com/robertfmurdock/Coupling/commit/29f5d2ca7) |
| [CPL-72](../work_completed/CPL-72-SERVERLESS_IAC_REPLACEMENT_PLAN.md) | archived | [~2026-12-02 10:00 -0500](https://github.com/robertfmurdock/Coupling/commit/5b3e0aa7a) | [~2026-12-08 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/e91d4a646) | unknown |
| [CPL-73](../work_completed/CPL-73-EXPRESS_DEFAULT_LOCAL_AND_TEST_RUNNER.md) | archived | [~2026-12-02 10:00 -0500](https://github.com/robertfmurdock/Coupling/commit/5b3e0aa7a) | [~2026-12-07 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/b2c98343f) | unknown |
| [CPL-74](../work_completed/CPL-74-DIRECT_CLOUDFORMATION_DEPLOYMENT.md) | archived | [~2026-12-02 10:00 -0500](https://github.com/robertfmurdock/Coupling/commit/5b3e0aa7a) | [~2026-12-07 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/449316653) | [~2026-12-05 08:45 -0500](https://github.com/robertfmurdock/Coupling/commit/a0fad6415) → [~2026-12-07 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/b2c98343f) |
| [CPL-75](../work_completed/CPL-75-SEPARATE_LOCAL_SERVER_ARTIFACT.md) | archived | [~2026-12-02 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/cbda74ccc) | [~2026-12-07 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/b2c98343f) | [~2026-12-03 14:00 -0500](https://github.com/robertfmurdock/Coupling/commit/7067ce2d8) → [~2026-12-03 14:45 -0500](https://github.com/robertfmurdock/Coupling/commit/7ac82ef74) |
| [CPL-76](../work_completed/CPL-76-CLIENT_ASSET_REUSE_INVESTIGATION.md) | archived | [~2026-12-03 22:00 -0500](https://github.com/robertfmurdock/Coupling/commit/601a6c90c) | [~2026-12-04 15:45 -0500](https://github.com/robertfmurdock/Coupling/commit/2c7137c57) | [~2026-12-03 08:30 -0500](https://github.com/robertfmurdock/Coupling/commit/6c2e12a52) → [~2026-12-03 22:00 -0500](https://github.com/robertfmurdock/Coupling/commit/601a6c90c) |
| [CPL-77](../work_completed/CPL-77-COUPLING_TRANSPORT_CRYPTOGRAPHY.md) | archived | [~2026-12-03 09:00 -0500](https://github.com/robertfmurdock/Coupling/commit/6241933b9) | [~2026-12-07 18:45 -0500](https://github.com/robertfmurdock/Coupling/commit/d0b943199) | [~2026-12-03 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/1bc93ace3) → [~2026-12-03 13:45 -0500](https://github.com/robertfmurdock/Coupling/commit/a475883d4) |
| [CPL-78](../work_completed/CPL-78-STREAM_TEST_LOG_VALIDATION.md) | archived | [~2026-12-03 13:45 -0500](https://github.com/robertfmurdock/Coupling/commit/f170cfc0a) | [~2026-12-03 18:00 -0500](https://github.com/robertfmurdock/Coupling/commit/047130ad4) | [~2026-12-03 18:00 -0500](https://github.com/robertfmurdock/Coupling/commit/047130ad4) (one match) |
| [CPL-79](../work_completed/CPL-79-JVM_CLI_HYBRID_TLS.md) | archived | [~2026-12-07 18:45 -0500](https://github.com/robertfmurdock/Coupling/commit/d0b943199) | [~2026-12-07 22:00 -0500](https://github.com/robertfmurdock/Coupling/commit/2127a7e83) | [~2026-12-07 18:45 -0500](https://github.com/robertfmurdock/Coupling/commit/d0b943199) → [~2026-12-07 19:45 -0500](https://github.com/robertfmurdock/Coupling/commit/a56d6e575) |
| [CPL-80](../work_completed/CPL-80-KFC_19_VITE_UPGRADE.md) | archived | [~2026-12-03 15:30 -0500](https://github.com/robertfmurdock/Coupling/commit/81f15a51e) | [~2026-12-03 15:30 -0500](https://github.com/robertfmurdock/Coupling/commit/81f15a51e) | [~2026-12-03 15:30 -0500](https://github.com/robertfmurdock/Coupling/commit/81f15a51e) (one match) |
| [CPL-81](../work_completed/CPL-81-SHARED_IMMUTABLE_CLIENT_ASSETS.md) | archived | [~2026-12-03 22:00 -0500](https://github.com/robertfmurdock/Coupling/commit/601a6c90c) | [~2026-12-04 23:30 -0500](https://github.com/robertfmurdock/Coupling/commit/1b6c16283) | unknown |
| [CPL-82](../work_completed/CPL-82-CHROME_HTTPS_TRUST_READINESS.md) | active at review | [~2026-12-04 10:00 -0500](https://github.com/robertfmurdock/Coupling/commit/294b575f3) | [~2026-12-07 18:45 -0500](https://github.com/robertfmurdock/Coupling/commit/d0b943199) | unknown |
| [CPL-83](../work_completed/CPL-83-DEPENDABOT_ALERT_EASY_WINS.md) | archived | [~2026-12-04 12:30 -0500](https://github.com/robertfmurdock/Coupling/commit/d8ade3796) | [~2026-12-04 13:15 -0500](https://github.com/robertfmurdock/Coupling/commit/6d37a63df) | [~2026-12-04 12:30 -0500](https://github.com/robertfmurdock/Coupling/commit/d8ade3796) → [~2026-12-04 13:15 -0500](https://github.com/robertfmurdock/Coupling/commit/6d37a63df) |
| [CPL-84](../work_completed/CPL-84-CLIENT_BUNDLE_STARTUP_AND_CACHE_REVIEW.md) | archived | [~2026-12-04 15:45 -0500](https://github.com/robertfmurdock/Coupling/commit/2c7137c57) | [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/92ce01ce9) | [~2026-12-04 22:45 -0500](https://github.com/robertfmurdock/Coupling/commit/114ac99a1) → [~2026-12-04 23:30 -0500](https://github.com/robertfmurdock/Coupling/commit/1b6c16283) |
| [CPL-85](../work_completed/CPL-85-CLIENT_RELEASE_VERSION_VISIBILITY.md) | archived | [~2026-12-04 18:00 -0500](https://github.com/robertfmurdock/Coupling/commit/8d678efab) | [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/99a8f3022) | [~2026-12-04 18:00 -0500](https://github.com/robertfmurdock/Coupling/commit/8d678efab) → [~2026-12-04 22:00 -0500](https://github.com/robertfmurdock/Coupling/commit/7b28d3a0a) |
| [CPL-86](../work_completed/CPL-86-AUTHENTICATED_FIXTURE_REUSE.md) | archived | [~2026-12-05 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/57b795e8f) | [~2026-12-05 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/57b795e8f) | [~2026-12-05 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/c17c67473) → [~2026-12-05 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/57b795e8f) |
| [CPL-87](../work_completed/CPL-87-FIRST_PARTY_AUTOREBASE.md) | archived | [~2026-12-05 10:15 -0500](https://github.com/robertfmurdock/Coupling/commit/51dc266ce) | [~2026-12-07 15:00 -0500](https://github.com/robertfmurdock/Coupling/commit/d56200335) | [~2026-12-07 15:00 -0500](https://github.com/robertfmurdock/Coupling/commit/ea00bd094) → [~2026-12-07 15:00 -0500](https://github.com/robertfmurdock/Coupling/commit/d56200335) |
| [CPL-88](../work_completed/CPL-88-JSMINTS_PLAYWRIGHT_ASSESSMENT.md) | active | [~2026-12-07 10:15 -0500](https://github.com/robertfmurdock/Coupling/commit/eff7d6b49) | [~2026-12-07 10:15 -0500](https://github.com/robertfmurdock/Coupling/commit/eff7d6b49) | [~2026-12-07 10:15 -0500](https://github.com/robertfmurdock/Coupling/commit/eff7d6b49) (one match) |
| [CPL-89](../work_completed/CPL-89-PARTICIPATION_CLOSEOUT_REVIEW.md) | archived | [~2026-12-07 11:00 -0500](https://github.com/robertfmurdock/Coupling/commit/a963b456a) | [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/99a8f3022) | [~2026-12-07 10:30 -0500](https://github.com/robertfmurdock/Coupling/commit/afec6eccf) → [~2026-12-07 11:00 -0500](https://github.com/robertfmurdock/Coupling/commit/a963b456a) |
| [CPL-90](../work_completed/CPL-90-CLIENT_RELEASE_VERSION_CLOSEOUT_REVIEW.md) | archived | [~2026-12-07 12:15 -0500](https://github.com/robertfmurdock/Coupling/commit/87659ddd6) | [~2026-12-08 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/e91d4a646) | [~2026-12-07 12:00 -0500](https://github.com/robertfmurdock/Coupling/commit/ad4f40085) → [~2026-12-07 12:15 -0500](https://github.com/robertfmurdock/Coupling/commit/707703147) |
| [CPL-91](../work_completed/CPL-91-AUTHENTICATED_FIXTURE_CLOSEOUT_REVIEW.md) | archived | [~2026-12-07 12:30 -0500](https://github.com/robertfmurdock/Coupling/commit/079f29e49) | [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/99a8f3022) | [~2026-12-07 12:15 -0500](https://github.com/robertfmurdock/Coupling/commit/e636ea957) → [~2026-12-07 12:30 -0500](https://github.com/robertfmurdock/Coupling/commit/079f29e49) |
| [CPL-92](../work_completed/CPL-92-GRAPHQL_REQUEST_TIME_OUTSIDE_COMMANDS.md) | active at analysis | [~2026-12-07 15:00 -0500](https://github.com/robertfmurdock/Coupling/commit/361c4a67d) | [~2026-12-07 15:00 -0500](https://github.com/robertfmurdock/Coupling/commit/361c4a67d) | [~2026-12-07 15:00 -0500](https://github.com/robertfmurdock/Coupling/commit/361c4a67d) (one match) |
| [CPL-93](../work_completed/CPL-93-CLIENT_PUBLICATION_VERIFICATION_COST.md) | active | [~2026-12-07 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/449316653) | [~2026-12-08 11:00 -0500](https://github.com/robertfmurdock/Coupling/commit/da124cd4d) | [~2026-12-07 16:30 -0500](https://github.com/robertfmurdock/Coupling/commit/449316653) → [~2026-12-08 11:00 -0500](https://github.com/robertfmurdock/Coupling/commit/da124cd4d) |
| [CPL-94](../work_completed/CPL-94-JVM_CLI_DOWNLOAD_ARTIFACT.md) | archived | [~2026-12-07 21:00 -0500](https://github.com/robertfmurdock/Coupling/commit/56bdfb20f) | [~2026-12-07 22:45 -0500](https://github.com/robertfmurdock/Coupling/commit/ae42460b6) | [~2026-12-07 19:45 -0500](https://github.com/robertfmurdock/Coupling/commit/934dade81) → [~2026-12-07 22:00 -0500](https://github.com/robertfmurdock/Coupling/commit/2127a7e83) |
| [CPL-95](../work_completed/CPL-95-INVALID_TOKEN_UNAUTHORIZED_RESPONSE.md) | active | [~2026-12-07 19:45 -0500](https://github.com/robertfmurdock/Coupling/commit/297cdea95) | [~2026-12-07 19:45 -0500](https://github.com/robertfmurdock/Coupling/commit/297cdea95) | unknown |
| [CPL-96](../work_completed/CPL-96-SPLIT_CONTEXT_GUIDANCE_BY_TRIGGER.md) | archived | [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/92ce01ce9) | [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/92ce01ce9) | [~2026-12-07 21:15 -0500](https://github.com/robertfmurdock/Coupling/commit/7dbaa4f33) → [~2026-12-07 21:30 -0500](https://github.com/robertfmurdock/Coupling/commit/92ce01ce9) |
| [CPL-97](../work_completed/CPL-97-JVM_CLI_NATIVE_ACCESS.md) | archived | [~2026-12-07 22:45 -0500](https://github.com/robertfmurdock/Coupling/commit/ae42460b6) | [~2026-12-07 22:45 -0500](https://github.com/robertfmurdock/Coupling/commit/ae42460b6) | [~2026-12-07 22:00 -0500](https://github.com/robertfmurdock/Coupling/commit/f9a5706ab) → [~2026-12-07 22:45 -0500](https://github.com/robertfmurdock/Coupling/commit/ae42460b6) |
| [CPL-98](../work_completed/CPL-98-CHECK_MARKDOWN_LINKS.md) | archived | [~2026-12-08 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/e91d4a646) | [~2026-12-08 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/e91d4a646) | [~2026-12-08 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/b56ac9d39) → [~2026-12-08 09:30 -0500](https://github.com/robertfmurdock/Coupling/commit/e91d4a646) |
| [CPL-99](../work_completed/CPL-99-WEEKLY_CLEANUP_USEFUL_RUNS.md) | archived | [~2026-12-08 11:00 -0500](https://github.com/robertfmurdock/Coupling/commit/c207f5bb6) | [~2026-12-08 13:30 -0500](https://github.com/robertfmurdock/Coupling/commit/0c10d3c58) | [~2026-12-08 11:00 -0500](https://github.com/robertfmurdock/Coupling/commit/c207f5bb6) → [~2026-12-08 13:30 -0500](https://github.com/robertfmurdock/Coupling/commit/0c10d3c58) |
| [CPL-100](../work/CPL-100-ISOLATED_LOCAL_STACKS.md) | active | [~2026-12-08 11:00 -0500](https://github.com/robertfmurdock/Coupling/commit/ec4ac547e) | [~2026-12-08 11:00 -0500](https://github.com/robertfmurdock/Coupling/commit/ec4ac547e) | [~2026-12-08 11:00 -0500](https://github.com/robertfmurdock/Coupling/commit/ec4ac547e) (one match) |
