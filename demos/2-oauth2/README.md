# 2. OAuth2 without writing OAuth code

`party-api` calls the IAM system through an API gateway that needs an OAuth2 token. The
app doesn't handle tokens at all: its sidecar gets the token, caches it and adds it to each
call. The client secret comes from a secret store.

## How it works

`identity-api` isn't a Dapr app. [`identity-endpoint.yaml`](../../resources/common/identity-endpoint.yaml)
is an HTTPEndpoint that maps the name `identity-api` to its URL, so `party-api` calls it
through its sidecar like any other app, and the sidecar's middleware applies to the call.

The [`oauth2-apigee`](../../resources/common/oauth2-apigee.yaml) component is an HTTP
middleware. [`config/party-api.yaml`](../../config/party-api.yaml) puts it in
`party-api`'s sidecar pipeline, which every call from the app goes through before it
leaves. The component reads its `clientId` and `clientSecret` from the `localsecrets`
secret store, so the values never appear in the YAML or the app.

![The oauth2-apigee middleware runs in party-api's sidecar pipeline, before service invocation sends the call to identity-api](../../docs/oauth-middleware.png)

The component is scoped to `party-api`; the other apps don't load it. More on middleware in
the [Dapr docs](https://docs.dapr.io/operations/components/middleware/).

## Try it

Call the IAM API directly, without a token:

```bash
curl -s -o /dev/null -w "%{http_code}\n" -X POST localhost:8091/identities -d '{}'
```

It returns `401`. Now the same call through `party-api`'s sidecar:

```bash
curl -s -X POST localhost:3500/v1.0/invoke/identity-api/method/identities \
  -H 'content-type: application/json' -d '{"partyId":"demo"}'
```

It returns `201` and a new login. The sidecar added the `Authorization` header on the way
out.

In the Dev Dashboard, **Components → oauth2-apigee** shows both secret references as
**RESOLVED** from `localsecrets`, and that only `party-api` loads it.

![Components page: oauth2-apigee with resolved secret references](../../docs/dashboard/d2-components-oauth.png)

`localsecrets` is a JSON file here. In a cluster it would be a cloud secret manager or
Vault, and nothing that references it changes.

![Components page: localsecrets keys and what references them](../../docs/dashboard/d2-components-secrets.png)

## What it replaces

The OAuth2 client manager, the gateway client with its proxy and TLS setup, and the client
properties: see [before](../../docs/before-dapr.md#oauth2-and-gateway-calls).

Previous: [1](../1-before-and-after/README.md) · Next: [3. Resiliency in YAML](../3-resiliency/README.md)
