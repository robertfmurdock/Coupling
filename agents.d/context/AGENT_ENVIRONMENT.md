# Agent Execution Environment

Read before rehearsing a release or deployment, accessing AWS, or diagnosing
Gradle, AWS or browser failures caused by the local environment. For build
logic, see the [Gradle playbook](GRADLE_PLAYBOOK.md).

## Release rehearsals

Authorization to rehearse covers simulation only. Trace every task and
subprocess that could create tags, upload packages or deploy changes. Prefer
inspecting the task graph or testing local packaging when that answers the
question.

Before running delivery code, verify two independent safeguards.

1. **Exclude live credentials.** Even a temporary checkout can inherit
   publishing credentials from Gradle user home or the environment.
2. **Block writes to every real destination.** Gradle's `--offline` flag
   leaves custom upload clients free to send requests. Mocking one service
   leaves the others reachable.

If either safeguard is missing, run only the safe steps and report what
remains untested. The [read-only cloud rule](../../AGENTS.md#commands-and-constraints)
applies throughout.

## AWS Parameters and Provisioning

Local Express startup and tests use the Stripe and test-account parameters
described in [Testing](TESTING_LOCAL_ENVIRONMENT.md).

Use the configured AWS identity with `ssm:GetParameters` and key decryption access.
Follow the [project's read-only cloud rule](../../AGENTS.md#commands-and-constraints)
for all changes, including existing deployment paths. Do not change AWS profiles or
copy credentials into tracked files, task inputs or logs. Remote GitHub secret
deletion and shell-profile edits are separate owner cleanup.

## AWS SSO and Gradle Daemons

- Before treating an AWS failure as an expired login, verify the active shell
  with `aws sts get-caller-identity`.
- If that succeeds but Gradle reports it cannot start `aws`, stop the daemon
  with `./gradlew --stop` and retry once. Gradle daemons retain the environment
  from when they started, including `PATH` and AWS profile variables.
- If the identity check reports missing or expired SSO credentials, ask the
  repository owner to run `aws sso login`; do not modify AWS profiles or try to
  bypass the configured credentials.

## Browser Tests and Sandboxed Daemons

Chrome launched by Gradle inherits the daemon's execution restrictions. On this
macOS agent host, browser startup has failed inside the sandbox and succeeded
outside it. Do not spend an initial run rediscovering this restriction.

- Run Gradle outside the agent sandbox from the first attempt, including focused
  Node/JVM tasks: they can otherwise start a sandboxed daemon that a later browser
  task reuses. Use the execution tool's outside-sandbox mode and existing matching
  permissions (such as `gradle-docker`) without asking for redundant confirmation.
  For `exec_command`, use `sandbox_permissions = "require_escalated"`; the active
  execution policy determines whether additional approval is actually needed.
- Reuse daemons started outside the sandbox. Do not routinely add `--no-daemon`:
  browser tests require an unsandboxed daemon, not a fresh or single-use daemon.
- If a daemon was accidentally started inside the sandbox, run `./gradlew --stop`
  outside the sandbox before retrying browser-bearing tasks, then run normally.
  If provenance is unknown, establish it or stop idle daemons once before the
  browser run. Avoid stopping another contributor's active build.
- On this machine, pass `./gradlew <tasks and options>` directly to the
  execution tool, with the repository as its working directory. If your
  harness approves commands by matching their text (for example, Codex's saved
  command rules), shell redirection (`>`, `2>&1`), pipelines (including `tee`),
  and shell wrappers can prevent the existing `./gradlew` approval from
  matching and trigger a new approval prompt. For long runs, pass `--console=plain`, use a short
  initial yield, poll the returned session ID, and inspect Gradle's reports
  for detailed results.
  If an environment wrapper is required, reuse a matching existing approval.
- If outside-sandbox execution is denied, report that blocker. Do not retry the
  same sandboxed browser launch, weaken tests, disable Chrome's own sandbox, or
  change global agent permissions to work around it.

Distinguish startup failures (`session not created`, Chrome exits before any
tests) from assertion failures after a browser session starts. A completed browser
suite with a navigation/assertion failure is not evidence to repeat sandbox
diagnosis. Record the actual failure and investigate its boundary.
For crashes in downloaded Chrome after an outside-sandbox run, see
[Chrome for Testing startup failures](TESTING_BROWSER.md#chrome-for-testing-startup-failures).
