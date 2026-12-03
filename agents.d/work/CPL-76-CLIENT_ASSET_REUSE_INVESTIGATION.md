# CPL-76 — Investigate cross-release client asset reuse

**Work card protocol: 2**

## Goal and constraints

Find out whether Coupling can get more use out of the static client assets it
already publishes. An image that stays the same across two releases should
ideally download once for a returning browser and occupy space once in S3.
Measure those benefits independently. The simplest worthwhile change might
deliver one or both.

Preserve what works about immutable releases. Each client version must keep
loading the exact assets it shipped with, including after a newer release goes
live or a rollback occurs. A changed asset must load correctly for the release
that references it.

## Feature Flow

Today, [the client build and publisher](../../client/build.gradle.kts) put each
release in its own S3 prefix. [The server](../../server/src/jsMain/kotlin/com/zegreatrob/coupling/server/express/route/IndexRoute.kt)
serves the selected client version, and the browser requests its assets.

Investigate what can be shared at two points in that flow. When the publisher
encounters an unchanged asset, can it reuse an existing S3 object? When a browser
that loaded release A opens release B, can it reuse the cached response for that
asset? The investigation ends at a recommendation for the owner.

## Acceptance evidence

- Estimate how much static asset content repeats across representative releases
  and how much future S3 storage could be avoided. Use available release
  artifacts or build outputs and identify the sample.
- Estimate what a returning browser could save in requests and transferred
  bytes. Distinguish reuse directly from cache from reuse after a network
  revalidation.
- Present the viable approaches, including keeping the current setup, with
  enough evidence to compare expected gains, publishing complexity, and safety
  for older releases. Recommend whether the opportunity is worth pursuing and
  what a first implementation would cover.

## Plan

1. Compare representative client releases to find which assets stay the same,
   which URLs change, and where the repeated bytes are concentrated.
2. Investigate options for browser reuse and S3 reuse. Use a small local
   experiment if it would resolve a consequential question about the strongest
   option.
3. Present the alternatives and recommendation for a decision before
   implementation.

## Execution Log

- Confirmed that the publisher uses a separate S3 prefix per client version.
  The amount of repeated content and the potential browser savings are open
  questions.
