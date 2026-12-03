# CPL-79 — Enable hybrid TLS on the JVM CLI path

**Work card protocol: 2**

## Goal and constraints

Provide a supported JVM CLI runtime/configuration that negotiates hybrid TLS
with Coupling's REST custom domain. Preserve CLI commands, certificate checking
and authentication. Keep the JavaScript CLI path unchanged. Do not assume this
requires upgrading the entire Gradle build or every user's JVM.

## Feature flow

JVM CLI command → existing SDK HTTP client → selected JVM TLS implementation →
REST custom domain. The endpoint already supports hybrid exchange; the observed
Corretto 22 CLI request selected classical X25519. See the
[transport findings](../context/POST_QUANTUM_TRANSPORT.md).

## Acceptance evidence

- A supported runtime and documented invocation or distribution negotiates
  `X25519MLKEM768` or another supported hybrid group on an actual JVM CLI request.
  Use a bounded handshake trace with synthetic invalid credentials to establish
  negotiation; no production mutation or new logging is necessary.
- Existing CLI/SDK checks establish command and authentication compatibility;
  run the repository's required full check for implementation changes.
- Document runtime requirements and the limits of compatibility with older JVMs.

## Plan

1. Inspect CLI packaging, JVM requirements and available maintained runtimes.
   Verify distribution-specific hybrid TLS support. Choose the smallest runtime
   or configuration change; surface any raised minimum Java version or broader
   build migration to the maintainer before committing to that design.
2. Implement and document the supported path, verify negotiation and run existing
   checks. Keep runtime installation or maintainer-only access needs visible as
   soon as discovered. No provider action is currently a prerequisite.

## Execution log

- Created from CPL-77's observed classical JVM CLI handshake. Oracle documents
  hybrid TLS in JDK 27; the exact distribution and packaging choice remains to
  be established. Primitive ML-KEM support alone is not sufficient evidence.
