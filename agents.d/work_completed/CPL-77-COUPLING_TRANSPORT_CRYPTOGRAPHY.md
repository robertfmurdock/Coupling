# CPL-77 — Close legacy API access and verify Coupling’s post-quantum transport

**Work card protocol: 2**

## Goal and constraints

Make the custom domains the supported REST entry points, align local Express
and Lambda on Node.js 24 through one checked-in server Node major, and verify
which connections carrying Coupling data negotiate hybrid post-quantum TLS.
Preserve existing browser, SDK, CLI, OAuth, webhook and live-update contracts.
Keep the build-tool Node pin in `.node-version` independent of the server runtime.

## Feature flow

- **Browser, SDK, CLI and integration callbacks → REST custom domain →
  API Gateway → Lambda.** The custom domain offers hybrid TLS key exchange.
  API Gateway rejects REST requests to the unsupported default
  `execute-api` hostname.
- **Checked-in server Node major → deployment and local startup.** Deployment
  renders `nodejs<major>.x` for every Lambda function. Compose resolves the
  Express image from the same value. Both run the existing server entry points.
- **Browser → CloudFront → API Gateway WebSocket origin → Lambda.** CloudFront
  offers hybrid TLS to browsers. The default WebSocket endpoint remains
  necessary for the current origin routing.
- **Lambda → DynamoDB and external providers.** The runtime and HTTP client
  determine the offered TLS groups. Verify negotiation on the client paths
  Coupling operates.

## Acceptance evidence

- API Gateway reports the default REST endpoint disabled for each Coupling
  REST API. The default hostname rejects requests and the corresponding
  custom domain still serves authenticated API calls. Existing route tests and
  unchanged custom-domain callback configuration cover integration compatibility;
  signed provider callback replay is optional, not a closure requirement.
- Render both supported release paths while they coexist and resolve Compose
  through the normal local launcher. Changing the source major in verification
  changes every rendered Lambda runtime and the Express image. The running
  Express container and deployed Lambda report the selected major. Exercise
  existing HTTP, authentication and live-update checks against the local server.
- Record representative TLS probes and the runtime/SDK configuration, clearly
  distinguishing observed negotiation from inference. A local Node 24 DynamoDB
  probe and a JVM CLI request cover the available client evidence; capturing
  the deployed Lambda connection's TLS group is optional. Confirm authenticated
  browser connection and live presence delivery through the CloudFront route.
  Pair-assignment replay is not required for this transport/runtime change.

## External dependencies

Current research inventory and ownership live in
[Post-quantum transport findings](../context/POST_QUANTUM_TRANSPORT.md).
[CPL-79](../work/CPL-79-JVM_CLI_HYBRID_TLS.md) owns the actionable JVM CLI
runtime follow-up; it does not reopen this card's delivered scope.

These are inventory notes for future work. CPL-77 can close independently of
provider responses, feature delivery or follow-up tickets.

- AWS controls hybrid key exchange support on the CloudFront-to-API Gateway
  WebSocket origin path. Browser-to-CloudFront hybrid negotiation is already
  available.
- Slack controls hybrid TLS support on its API and webhook endpoints.
- Auth0 controls post-quantum JWT signing and key rollover. AWS controls
  post-quantum public certificate support for the ACM, API Gateway and
  CloudFront integrations Coupling uses.

## Plan

Complete. All default REST endpoints reject requests; custom-domain authenticated
access and live browser presence delivery work. Local Express and Lambda use
Node 24 from one checked-in source. Representative probes establish the observed
TLS capabilities and limitations recorded below. The exact deployed DynamoDB
TLS group and signed callback replay remain unmeasured optional observations.
Deployment simplification and its release verification remain with
[CPL-74](../work/CPL-74-DIRECT_CLOUDFORMATION_DEPLOYMENT.md).

## Execution log

- A second closeout pass reviewed the changed Gradle task inputs, lazy runtime
  provider wiring, cache annotations, output ownership and configuration-cache
  boundaries, using the Gradle skill's relevant checks. Testmints review removed
  the redundant single-detail endpoint update scenario; the fuller AWS dependency
  scenario retains its execution assertion and reporting evidence. Removed the
  unused current-template result while preserving legacy rollback-artifact
  checks. This was a scoped review of the changed deployment path, not a complete
  repository Gradle audit. The simplification release's Build job in run
  47172695774 succeeded; its separate dashboard job was still running at review.
  Validation initially failed in validateTestJsonl because the accumulated
  approximately 1 GB log exceeded Java's string-array limit. Preserved the log
  in /tmp and used the existing coupling.testLog.reset option; the complete
  check then passed, reusing the completed test results. No analyzer or
  deployment behavior was changed to accommodate the local log accumulation.

- Closeout review checked runtime ownership and propagation, both template
  renderers, REST output compatibility, WebSocket routing preservation, and
  tests at the rendering and release boundaries. The tests assert observable
  endpoint/runtime values and exercise AWS execution failures; no additional
  implementation change was needed. Corrected the stale architecture runtime
  source note. Existing full-check and successful deployment evidence applies;
  optional direct probes do not hold the card open.

- The maintainer clarified that acceptance should use proportionate, feasible
  evidence and surface maintainer-dependent checks during drafting or as soon
  as discovered. Direct deployed DynamoDB handshake capture and signed provider
  replay were investigation ideas rather than necessary proof of this change.
  Existing runtime/configuration evidence, representative probes, route tests,
  release results and authenticated browser checks support closeout review.
  No claim is made that the deployed DynamoDB TLS group was directly observed.

- 2026-12-03. An authenticated sandbox browser opened the existing CPL-74
  smoke party in two tabs. Both displayed two viewers; after closing one tab,
  the remaining tab changed to one viewer without reload. This verifies
  authenticated connection, presence broadcast and disconnect delivery.
  The served page config names `socket.sandbox.coupling.zegreatrob.com`, and
  AWS maps that hostname through CloudFront distribution E155H72X8X1574 to
  the sandbox WebSocket API. Pair-assignment message delivery was not exercised.
- 2026-12-03. All three custom-domain Slack command routes returned HTTP 400
  for an unsigned empty POST, matching the earlier baseline. This proves route
  reachability and rejection behavior, not a signed provider callback. The
  sandbox Lambda still reports `nodejs24.x` with no NODE_OPTIONS override.
  DynamoDbProvider uses the standard SDK configuration without a custom TLS
  handler. These facts do not establish the deployed connection's TLS group;
  that acceptance gap remains explicit.

- 2026-12-03. Release run 47167774540 completed successfully. AWS now reports
  `disableExecuteApiEndpoint=true` for all three REST APIs, with their original
  IDs preserved. Requests to each default stage health URL returned HTTP 403;
  each corresponding custom-domain health URL returned HTTP 200. The release's
  production CLI `party list` and `contribution save` steps both completed
  successfully after the update. Provider callbacks, deployed DynamoDB TLS
  negotiation, and browser delivery through CloudFront remain unverified.

- 2026-12-03. Read-only AWS CLI and handshake checks found hybrid
  `X25519MLKEM768` on the three REST custom domains, three CloudFront WebSocket
  viewer hostnames, the assets hostname and the Auth0 tenant. The default REST
  endpoints were enabled with `TLS_1_0`, and the production endpoint accepted
  TLS 1.0. No stack imports the REST endpoint exports. External consumers
  still need verification. The production WebSocket origin negotiated
  classical `X25519` in a direct probe. Slack API and webhook hosts also
  negotiated classical `X25519`. Auth0 JWKS advertises RSA-2048 `RS256` and
  the production API and socket certificates use ECDSA P-256.
  [Joint statement](https://www.nsa.gov/Press-Room/Press-Releases-Statements/Press-Release-View/Article/4662453/joint-statement-from-oncd-nsa-and-cisa-on-recent-advances-in-cryptographic-and/)
  · [API Gateway policy support](https://docs.aws.amazon.com/apigateway/latest/developerguide/apigateway-security-policies.html)
- 2026-12-03. All 15 Coupling Lambdas use Node.js 22. Local Express uses
  `node:26.13.0`. Use the Node.js 24 upgrade to give both server entry points
  one version source. AWS lists May 30, 2027 as the Lambda Node.js 22
  deprecation date. [Lambda runtime schedule](https://docs.aws.amazon.com/lambda/latest/dg/lambda-nodejs.html)
- 2026-12-03. The REST APIs still expose their default endpoints and all
  three stages lack access-log settings. The repository scan found no caller
  using the REST export or a literal default REST URL. The CLI audiences and
  configured stage public URLs point to the custom domains. Slack's generated
  OAuth redirect uses the stage public URL. Provider-side callback
  registrations and external traffic still need verification.
- 2026-12-03. The root `.env` supplies the server major to direct Compose
  and both release renderers. The sandbox renders and Compose config followed
  a temporary change from 24 to 22. The normal Gradle launcher started
  Express on Node v24.23.0 and served the HTTPS health route through Caddy.
  The CloudFormation guard accepts an in-place Lambda runtime change.
  Deployed runtime verification awaits release.
- 2026-12-03. The JVM CLI's `party list` request to the sandbox REST
  custom domain negotiated TLS 1.3 with classical `x25519` on Corretto 22.
  The request used a synthetic invalid credential to exercise the TLS path.
  The key share was read from the CLI's JSSE ServerHello trace.
- 2026-12-03. REST request completion logs now include the API Gateway
  request-context domain and response status. Bundled Lambda health requests
  using simulated custom and default domains both returned HTTP 200 and
  recorded the gateway domain even with a conflicting HTTP Host header.
  The logs cover requests that reach the REST Lambda. Gateway-side rejections
  and externally registered callback URLs require separate evidence.
- 2026-12-03. The [runtime release](https://github.com/robertfmurdock/Coupling/actions/runs/47123985692)
  updated all 15 Lambda functions to `nodejs24.x` across the three stacks.
  The sandbox REST Lambda emitted a Node 24 startup record. All three
  custom-domain health routes returned HTTP 200 after deployment, and REST
  API IDs were preserved. The default REST hostnames remain enabled.
- 2026-12-03. A certificate-validated local connection from Node v24.23.0
  to the regional DynamoDB endpoint negotiated TLS 1.3 with
  `X25519MLKEM768`. This exercised a local TLS socket. No CloudTrail trail
  or event data store was configured to supply evidence for the deployed
  Lambda SDK connection.
- 2026-12-03. The maintainer confirmed the default REST hostnames are
  unsupported. Expected traffic is too low to establish caller usage by
  observation. Remove the unreleased hostname logging and proceed with
  endpoint closure based on the support decision.
- 2026-12-03. Direct CloudFormation and Serverless packages both disable the
  default REST endpoint and retain the REST export name with the custom
  domain as its value. The WebSocket API uses its existing endpoint routing.
  The direct renderer rotates the REST deployment so the flag takes effect,
  and the change-set guard requires the REST API change to be in place.
- 2026-12-03. The [endpoint release attempt](https://github.com/robertfmurdock/Coupling/actions/runs/47132154981)
  rejected `Modify AWS::ApiGateway::Method ApiGatewayMethodAny` in all three
  stacks. The release guard deleted the rejected change sets. CloudTrail
  retained their identifiers but no review details, and the local read-only
  role received `AccessDenied` when creating a sandbox preview. All three
  default endpoints remained enabled and all three custom health routes
  returned HTTP 200.
- 2026-12-03. The release guard now reports all rejected resource changes
  before deleting the change set. It reports the replacement status and
  property and dependency metadata without logging property values. The next
  attempt reported that the root method and proxy resource depend on
  `ApiGatewayRestApi.RootResourceId`, and the proxy method references the
  proxy resource. No change set executed.
- 2026-12-03. The release guard now accepts those three API Gateway changes
  only when CloudFormation reports the expected property, dependency source,
  cause and recreation metadata, and resource properties are identical in
  the current and proposed templates. The original `Integration` reference
  checks still apply to method changes; other property changes remain blocked.
  The focused guard tests and full `./gradlew check` passed. The endpoint
  release and deployed endpoint behavior remain to be verified.
- 2026-12-03. The next [release attempt](https://github.com/robertfmurdock/Coupling/actions/runs/47151945164)
  reported both the expected API Gateway dependency and the unchanged Lambda
  `Integration` detail on each method. The initial regression fixture modeled
  only the dependency detail, so the guard correctly rejected the real AWS
  review. Updated the guard and fixture to require both exact details on
  methods. Focused tests and `./gradlew check` passed; the change sets were
  deleted without execution pending another release attempt.
- The maintainer clarified that resource-change categories should not be
  separately allowlisted in deployment code. Keep AWS change-set reporting,
  then let CloudFormation apply the proposed template under the existing
  deploy role's permissions. An AWS failure ends the release and is handled by
  CloudFormation's stack update behavior. The REST endpoint release and
  deployed behavior still need verification.
