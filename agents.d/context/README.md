# Context Index

Start with [AGENTS.md](../../AGENTS.md), the canonical shared entry. Root `CLAUDE.md`
and `.github/copilot-instructions.md` are committed adapters to it. Guidance is
available before any build runs; edit Markdown directly without regeneration.

## Read When Relevant

| Document | When to read | Owns |
| --- | --- | --- |
| [Agent failure log](../failure-log.md) | Reporting a consequential error in agent judgment | Inclusion criteria, incident evidence and corrections |
| [Direction log](../direction-log.md) | Recording or tracing lasting owner direction | Original wording, context and revisions |
| [Work card observations](../work-card-observations.md) | A card practice or tool materially helps or hinders delivery | Observations and resulting process decisions |
| [Architecture](ARCHITECTURE_CANONICAL.md) | Ownership or cross-module design | Module boundaries and system-specific paths |
| [Testing](TESTING.md) | Behavior changes or test edits | Test-first development, TestMints, scenario design |
| [Browser and UI testing](TESTING_BROWSER.md) | Rendered UI, client interaction or accessibility, browser/E2E suites, browser performance, or a browser that fails to start | UI suite choice, browser and visual evidence, E2E diagnostics |
| [Local integration environment](TESTING_LOCAL_ENVIRONMENT.md) | Endpoint, SDK integration or E2E tests, `:server:start`, or their credentials | Local stack, test-account passwords, SSM access |
| [Production style](PLAYBOOK_CODE_STYLE.md) | Production source edits | Kotlin design, formatting, and interop conventions |
| [Examples](FEW_SHOT_CODE_STYLE.md) | A production style decision needs illustration | Illustrative patterns; verify against current code |
| [GraphQL](PLAYBOOK_GRAPHQL.md) | Schema, operation, or mutation changes | Cross-layer synchronization and validation recipe |
| [Gradle](GRADLE_PLAYBOOK.md) | Build/dependency/automation edits or build failures | Build conventions, task wiring, cache policy |
| [Agent execution environment](AGENT_ENVIRONMENT.md) | Release rehearsals, AWS access or resources, or environmental Gradle, AWS or browser failures | Write isolation, AWS parameters and provisioning, SSO and daemon diagnosis, sandboxed browser runs |
| [Tooling purpose and lifetime](TOOLING_LIFETIME.md) | Adding, expanding or retaining a script, harness, fixture framework or automation | When tooling is justified, temporary experiments, removal |
| [GitHub Actions](GITHUB_ACTIONS_PLAYBOOK.md) | Workflow edits | CI orchestration and safety gates |
| [Work cards](WORK_CHECKLIST.md) | Multi-commit work or handoffs | Safe slice planning and durable progress |
| [Closing a work card](WORK_CLOSEOUT.md) | A card's acceptance evidence is complete, or closing or reopening an older card | Whole-change review, closeout review, archiving and reopening |
| [Owner values and domain philosophy](PERSONA.md) | Product language, collaboration metrics, visualizations, recommendations, or competing design choices | Product philosophy, team agency, collaboration, and decision preferences |
| [Contribution visualizations](CONTRIBUTION_VISUALIZATIONS.md) | Contribution visualization work | Feature-specific design context |
| [Post-quantum transport](POST_QUANTUM_TRANSPORT.md) | TLS/runtime or cryptographic migration work | Observed capabilities, limitations, provider ownership and feasible follow-up |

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
