# 1. What Dapr takes off your plate

The code a developer writes with Dapr, compared to without it. Start the apps first
([Set up](../../README.md#set-up)).

**1. The "before".** [`docs/before-dapr.md`](../../docs/before-dapr.md) is what `party-api`
would need without Dapr: an OAuth2 client, proxy and TLS setup, Resilience4j config and
Kafka producer settings, in every service.

**2. The "after".** [`Downstream.java`](../../party-api/src/main/java/com/singtel/demo/party/Downstream.java)
is a plain Spring `RestClient` pointed at `localhost:3500`. Each call names the target and
the path. No token, retry or broker code.

**3. Create a customer.**

```bash
curl -s -X POST localhost:8080/tmf-api/partyManagement/v5/individual \
  -H 'content-type: application/json' \
  -d '{"givenName":"John","familyName":"Smith","contactMedium":[{"mediumType":"email","emailAddress":"john.smith@example.com"}]}'
```

Behind that one request, `party-api` goes through its sidecar to create the person in
`party-registry`, add the email, assign the `PortalUser` role, create the login in
`identity-api` with an OAuth2 token, and publish an event to `notification`.
`party-registry` also syncs the customer to `legacy-crm`.

You get back a TMF632 `Individual` with an ID like `IND-3f9a1c` and status `initialized`.

**4. See it in the dashboard.**

- **Applications → party-api**: the app and its sidecar, and the components the sidecar
  loaded from YAML.
- **Logs → party-registry**, pick **DAPRD**, search the new ID: each call the sidecar
  received for that customer, and its call to `legacy-crm`, all with one trace ID.

![party-api detail: application and sidecar status, loaded components](../../docs/dashboard/d1-app-party-api.png)

![party-registry sidecar logs for the new customer ID, one trace ID](../../docs/dashboard/d1-logs-party-registry.png)

Next: [2. OAuth2 without writing OAuth code](../2-oauth2/README.md)
