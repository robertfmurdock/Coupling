# Post-quantum transport findings

Evidence recorded on 2026-12-03 in
[CPL-77](../work_completed/CPL-77-COUPLING_TRANSPORT_CRYPTOGRAPHY.md).
These observations describe particular clients and connections, not a guarantee
that every request negotiates the same algorithms. Recheck provider capabilities
when acting on a finding.

## What the findings mean

Hybrid TLS key exchange such as `X25519MLKEM768` combines classical and
post-quantum components. It addresses the risk of recording encrypted traffic
now and decrypting it with a future quantum computer. Classical `X25519` does
not provide that post-quantum protection. These findings do not demonstrate
present-day compromise.

Certificate and JWT signatures are separate authentication concerns. Hybrid
TLS key exchange does not make an ECDSA certificate or RSA JWT signature
post-quantum. Signature migration requires compatible issuers, verifiers and
protocols; changing one algorithm in Coupling alone is insufficient.

## Paths, evidence and ownership

| Path or mechanism | Evidence | Prime mover and next action |
| --- | --- | --- |
| Browser/client to REST custom domains | Probes negotiated hybrid `X25519MLKEM768` on all three domains | Coupling maintains supported custom-domain routing; clients must offer compatible groups |
| Default REST hostnames | Disabled; all three stage health URLs return 403 | Coupling completed closure of this unsupported path |
| Browser to CloudFront WebSocket viewer | Viewer-host probes negotiated hybrid; authenticated sandbox presence broadcasts and disconnect updates worked | Coupling maintains client/runtime compatibility; actual browser group was not captured |
| CloudFront to API Gateway WebSocket origin | Direct origin probe negotiated classical `X25519`; this did not capture CloudFront's own connection | AWS owns CloudFront origin and API Gateway capabilities. Recheck both before proposing a configuration change; the exact managed hop remains unobserved |
| JVM CLI to REST custom domain | Actual CLI request negotiated classical `x25519` on Corretto 22 and hybrid `X25519MLKEM768` on Corretto 25.0.5.1 LTS and 27 (2026-12-07) | The JVM CLI targets Java 25 and refuses runtimes whose TLS lacks `X25519MLKEM768`; see [CPL-79](../work_completed/CPL-79-JVM_CLI_HYBRID_TLS.md) and the [CLI README](../../cli/README.md#jvm-runtime) |
| Lambda to DynamoDB | Local Node 24 TLS socket negotiated hybrid against regional DynamoDB; deployed Lambda uses Node 24 and standard SDK configuration | Coupling owns runtime/configuration and optional further verification. Deployed SDK negotiation was not observed; this is uncertainty, not a demonstrated classical connection |
| Slack API and webhook hosts | Direct probes negotiated classical `X25519` | Slack owns endpoint support; Coupling adopts compatible client settings when available. Probe direction does not prove how Slack connects to Coupling |
| Auth0 JWT signatures | Observed JWKS uses RSA-2048 `RS256` | Auth0 must offer supported signing/key-rollover capabilities; Coupling then verifies library and consumer compatibility |
| Public TLS certificates | Observed production API/socket certificates use ECDSA P-256 | AWS/ACM, certificate authorities, browsers and TLS libraries drive ecosystem support; Coupling adopts supported certificate options |
| Auth0 tenant and assets TLS | Host probes negotiated hybrid | Coupling maintains compatible callers; this says nothing about JWT signing algorithms |

The system is not uniformly post-quantum. The managed WebSocket origin path
needs provider capability clarification. Avoid describing configuration
inference or a direct endpoint probe as observation of a managed connection.

## Feasible follow-up

[CPL-79](../work_completed/CPL-79-JVM_CLI_HYBRID_TLS.md) resolved the JVM CLI
limitation by targeting Java 25 and requiring hybrid TLS support at startup. Provider-dependent items are research inventory, not pending implementation
cards. A new card needs an available capability and an outcome Coupling can
deliver. Direct Lambda handshake capture and signed provider callback replay
are optional investigations unless a concrete requirement makes them necessary.
Surface maintainer access, instrumentation or manual-action dependencies while
drafting any follow-up; do not require production logging and elapsed observation
merely to strengthen these findings.

## Sources

- [API Gateway security policies](https://docs.aws.amazon.com/apigateway/latest/developerguide/apigateway-security-policies.html)
- [CloudFront viewer TLS details](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/adding-cloudfront-headers.html)
- [Oracle JVM post-quantum TLS support and backport plans](https://blogs.oracle.com/java/post-quantum-cryptography-in-long-term-support-jdk-releases)
- [JDK 27 release notes](https://www.oracle.com/java/technologies/javase/27all-relnotes.html)

Oracle documents hybrid TLS support in JDK 27. Availability and backports vary
by JVM distribution; verify the chosen runtime rather than assuming that ML-KEM
primitive support alone enables TLS negotiation.
