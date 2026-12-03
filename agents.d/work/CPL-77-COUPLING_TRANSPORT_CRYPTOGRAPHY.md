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
  Once direct callers have migrated, API Gateway rejects REST requests to
  the default `execute-api` hostname.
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
  custom domain still serves authenticated API calls and integration callbacks.
  Existing health checks alone cannot establish rejection or client compatibility.
- Render both supported release paths while they coexist and resolve Compose
  through the normal local launcher. Changing the source major in verification
  changes every rendered Lambda runtime and the Express image. The running
  Express container and deployed Lambda report the selected major. Exercise
  existing HTTP, authentication and live-update checks against the local server.
- Check negotiation on a representative deployed Lambda-to-DynamoDB request
  and a JVM CLI request to the REST custom domain. Record what the deployed
  clients negotiate. Confirm browser WebSocket upgrades and live delivery
  through the existing CloudFront route.

## External dependencies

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

1. Check API Gateway access evidence and known SDK, CLI, webhook and deployment
   consumers for direct REST URL use. Migrate any supported callers and reconcile
   the REST stack output and its consumers before disabling the default REST
   endpoint. Apply the setting through the supported deployment paths and
   verify direct rejection and custom-domain continuity together.
2. Add one checked-in server Node major near the deployment inputs and set it
   to 24. Wire it into the direct CloudFormation renderer, the Serverless
   renderer while supported, and the existing Compose startup path. Preserve
   any documented direct Compose invocation. Review the CloudFormation
   change-set guard for intentional runtime changes and confirm the runtime
   update can ship without replacing the API or its stages. Coordinate
   overlapping deployment and local launcher edits with
   [CPL-74](CPL-74-DIRECT_CLOUDFORMATION_DEPLOYMENT.md) and
   [CPL-75](CPL-75-SEPARATE_LOCAL_SERVER_ARTIFACT.md).
3. Verify the TLS negotiation and WebSocket behavior at the Coupling-owned
   boundaries in the acceptance evidence.

## Execution log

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
