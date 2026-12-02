# 2. OAuth2 without writing OAuth code

The sidecar gets the OAuth2 token and adds it to the call, so the app doesn't.

**1. Call the IAM API directly, without a token.**

```bash
curl -s -o /dev/null -w "%{http_code}\n" -X POST localhost:8091/identities -d '{}'
```

`401`: the API needs a bearer token.

**2. Make the same call through the sidecar.**

```bash
curl -s -X POST localhost:3500/v1.0/invoke/identity-api/method/identities \
  -H 'content-type: application/json' -d '{"partyId":"demo"}'
```

`201` and a new login. `party-api`'s sidecar fetched a token from the token server, cached
it and added the `Authorization` header. The middleware sits in the sidecar's pipeline,
which every call from the app goes through
([Dapr middleware docs](https://docs.dapr.io/operations/components/middleware/)).

![The oauth2-apigee middleware runs in party-api's sidecar pipeline, before service invocation sends the call to identity-api](../../docs/oauth-middleware.png)

**3. See it in the dashboard.** **Components → oauth2-apigee**:

- `clientId` and `clientSecret` show **RESOLVED** from the `localsecrets` store. The values
  never appear in the YAML or the app.
- Only `party-api` loads it.

![Components page: oauth2-apigee with resolved secret references](../../docs/dashboard/d2-components-oauth.png)

`localsecrets` is a JSON file here. In a cluster it would be a cloud secret manager or
Vault, and nothing that references it changes.

![Components page: localsecrets keys and what references them](../../docs/dashboard/d2-components-secrets.png)

**Removed from the app:** the OAuth2 client manager, the gateway client with its proxy and
TLS setup, and the client properties
([before](../../docs/before-dapr.md#oauth2-and-gateway-calls)). The middleware is switched
on in [`config/party-api.yaml`](../../config/party-api.yaml).

Previous: [1](../1-before-and-after/README.md) · Next: [3. Resiliency in YAML](../3-resiliency/README.md)
