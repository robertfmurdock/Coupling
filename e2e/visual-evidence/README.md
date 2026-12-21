# Visual evidence

From the repository root, with Docker running and the configured AWS credentials
available for local SSM secrets:

```sh
./gradlew :e2e:captureVisualEvidence \
  -PcaptureFixture=contribution-overview -PcaptureLabel=Before \
  -PcaptureViewport=1280x900 --no-daemon
```

Supported fixtures are `contribution-overview`, `contribution-participation`,
`contribution-participation-baseline`, `contribution-participation-table`,
`contribution-stories`, `contribution-story-cards`,
`party-secrets`, `developer-settings`, `demo-party-callout`, `demo-player-callout` and
`about-page`. The
participation fixtures use the same records and players to capture the existing
pair frequency view or the percentage chart and its daily values. Use the table
fixture to frame populated rows at narrow widths.

Contribution fixtures use `withDisposableParty` from browser test support.
Each capture uses a unique party ID and keeps the same fixture data and
manifest seed across runs. The helper removes the owned party after capture,
including when preparation or capture fails.

The Party Secrets fixture loads a disposable party with undated full access
and a read-only credential expiring in June 2040. It captures the list and
creation form without revealing tokens.

The Developer settings fixture authenticates with the E2E test account, clears only
the app-owned client-log namespace for a stable status count, and frames the
Developer settings heading with the recovery controls. The demo callout fixtures
open a fixed frame of the public `/demo` sequence without an account: the
party-name callout and the player callout. Each waits for its callout heading,
so a changed demo sequence fails the capture instead of photographing another
frame. The About page fixture opens the public `/about` route without an
account and scrolls to the bottom of its frame, where the client version line
sits; a missing version line fails the capture. The version shown is whatever
the local build baked in (`development` unless the build runs with a release
version, e.g. `-Pversion=1.1.974`).

Treat the fixtures as a durable library. When new work needs repeatable
evidence, extend an existing fixture or add one beside these, and commit it
with the work instead of a throwaway setup patch. Name each fixture for the
state it frames, record its conditions in the manifest, and give it its own
seed when its data diverges, so later work can capture the same state again.
For example:

```sh
./gradlew :e2e:captureVisualEvidence \
  -PcaptureFixture=developer-settings -PcaptureLabel=After-desktop \
  -PcaptureViewport=1280x900 --no-daemon
```

The Developer settings fixture records its seed and setup conditions in the
manifest. Use the same browser, viewport, theme, and fixture conditions for
before/after pairs.

The task builds and starts the local stack and requires the normal E2E network
access. Agents must run it outside the sandbox; see the
[agent execution environment](../../agents.d/context/AGENT_ENVIRONMENT.md#browser-tests-and-sandboxed-daemons).
Use `-PcaptureViewport=390x844` for narrow evidence and `-PcaptureLabel=After` for
the matching later capture. Defaults are `contribution-overview`, `Capture`, and
`1280x900`. Viewport dimensions must be integers from 1 to 8192; unsupported sizes
fail. `WDIO_CHROME_BINARY` selects an installed Chrome when needed.

## Inspect the result

The printed manifest path identifies a unique run directory under
`e2e/build/reports/visual-evidence/`, containing `capture.png` and `manifest.json`.
Inspect the image and require `status: complete`. `partial`, `captured`, and
`failed` are not completed evidence; `captured` still awaits runner cleanup.

The manifest records source revision/dirty state, fixture conditions, label,
browser/version, theme, scale, requested/actual viewport and PNG dimensions.
Preserve the diff for dirty checkouts. Captures always execute; repeated labels
preserve all runs. Copy evidence elsewhere before `clean` removes build output.
Runner reports are in `e2e/build/reports/visual-evidence-runner/`.

## Compare captures

The fixture uses fixed contribution data, light theme, UTC, en-US, and scale 1,
with animations and external avatars disabled. Save Timestamp display text is
normalized to `12:00:00, 2026-11-19`; server records are unchanged. These conditions
are recorded in the manifest. Capture waits for the summary, fonts and images.

Match fixture version, viewport, theme, browser version and scale for Before/After.
These are viewport screenshots: narrow overflow is preserved, and narrow size
alone is not mobile device emulation. Remote assets/browser upgrades can affect
rendering. Do not run captures concurrently or alongside E2E tests against the
same stack: they share a test account, and normal E2E setup clears its parties.
After a forced process kill or host crash, inspect for orphaned browser processes.

## Upload explicitly

Follow the [work-card evidence procedure](../../agents.d/context/TESTING_BROWSER.md#record-visual-evidence):

```sh
gh issue comment <issue-number> --body 'Implementation: <commit-sha>; viewport/PNG: 390x844; scale 1' \
  --attach './e2e/build/reports/visual-evidence/<before-run>/capture.png#Before — narrow' \
  --attach './e2e/build/reports/visual-evidence/<after-run>/capture.png#After — narrow'
```

Verify the attachments. Uploads are operator actions; review raw runner logs for
credentials before sharing them.
