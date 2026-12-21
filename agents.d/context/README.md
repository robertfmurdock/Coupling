# Context Index

Start with [AGENTS.md](../../AGENTS.md), the canonical shared entry. Root `CLAUDE.md`
and `.github/copilot-instructions.md` are committed adapters to it. Guidance is
available before any build runs; edit Markdown directly without regeneration.

## Read When Relevant

Read every matching guide before starting the task.

| Task | Guidance |
| --- | --- |
| Ownership or cross-module design | [Architecture](ARCHITECTURE_CANONICAL.md) |
| Production edits | [Code style](PLAYBOOK_CODE_STYLE.md) and optional [examples](FEW_SHOT_CODE_STYLE.md) |
| Product language, collaboration metrics, recommendations or design choices | [Domain philosophy](PERSONA.md) |
| Contribution visualizations | [Visualization guide](CONTRIBUTION_VISUALIZATIONS.md) and [domain philosophy](PERSONA.md). Update the inventory and conventions in the same change. |
| Behavior changes or test work | [Testing](TESTING.md). Use `$testmints` when writing or reviewing TestMints tests if installed. [Upstream skill](https://github.com/robertfmurdock/testmints/tree/master/skills/testmints) via `$skill-installer`. |
| UI, browser or E2E work | [Browser and UI testing](TESTING_BROWSER.md). See the UI rule below. |
| Endpoint, SDK or E2E suites, local stack or credentials | [Local integration environment](TESTING_LOCAL_ENVIRONMENT.md) |
| Schema, operations or mutation routing | [GraphQL](PLAYBOOK_GRAPHQL.md). Synchronize schema, server, SDK and tests. |
| Build logic, dependencies, automation or build failures | [Gradle](GRADLE_PLAYBOOK.md). Use `$gradle-best-practices` for build logic edits and reviews. |
| Rehearsals, AWS access, credentials, sandbox or daemon failures | [Execution environment](AGENT_ENVIRONMENT.md) |
| Adding, expanding or retaining tooling | [Tooling lifetime](TOOLING_LIFETIME.md) |
| Workflow edits | [GitHub Actions](GITHUB_ACTIONS_PLAYBOOK.md) |
| Multi-commit work or handoffs | [Work cards](WORK_CHECKLIST.md) |
| Closing or reopening a card | [Closeout](WORK_CLOSEOUT.md) |
| TLS or cryptographic migration | [Transport](POST_QUANTUM_TRANSPORT.md) |

Before changing HTML, CSS, interactions or accessibility, search Modern Web
Guidance for the pattern and read the applicable advice. If unavailable,
report the gap and consult current authoritative web-platform documentation.
Preserve visuals and placement unless a change is authorized.

Use the [failure log](../failure-log.md) for consequential judgment errors,
the [direction log](../direction-log.md) for lasting owner intent and
[work card observations](../work-card-observations.md) for material effects
of the tool or process.

Cleanup strategies (`agent-strategy-*.md`) are loaded by the weekly-cleanup prompt
for the selected strategy; they are not general startup instructions. Utilities and
their troubleshooting notes live in `agents.d/utilities/`.

## Maintaining Guidance

Keep each rule in one authoritative home; link to specialist guidance rather than
copying it. A work card is never that home. When card work establishes a convention
or invariant that later work must follow, add it to the guidance document that owns
the area in the same change, and link to it from the card. If no document fits, add
one to the table above. Add durable repository knowledge and decisions, not generic
engineering recipes or transcripts. Update active consumers when a reference
changes. Historical work cards and cleanup logs record past decisions and are not
current instructions.

The design follows [OpenAI's guidance on task-relevant context](https://developers.openai.com/blog/rethinking-skills-and-prompts-for-gpt-6-astra)
and [Anthropic's guidance on concise repository instructions](https://code.claude.com/docs/en/best-practices).
Separate agent contexts are a selective tool, not a proven performance improvement
for this repository; no benchmark is implied by this structure.
