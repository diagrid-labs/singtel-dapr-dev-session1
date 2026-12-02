# 1. What Dapr takes off your plate

Without Dapr, every Spring service carries its own integration code: an OAuth2 client for
the gateway, proxy and TLS settings, Resilience4j config and Kafka producer settings. With
Dapr, that work moves into a sidecar next to the app, and the app makes plain HTTP calls to
`localhost`.

## How it works

[`docs/before-dapr.md`](../../docs/before-dapr.md) shows what `party-api` would need without
Dapr. [`Downstream.java`](../../party-api/src/main/java/com/singtel/demo/party/Downstream.java)
shows what it has instead: a plain Spring `RestClient` pointed at `localhost:3500`, its
sidecar. Each call names the target app and the path. There is no token, retry or broker
code.

One request to `party-api` creates a customer. Behind it, `party-api` goes through its
sidecar to:

1. create the person in `party-registry`
2. add the email address
3. assign the `PortalUser` role
4. create the login in `identity-api`, with an OAuth2 token the sidecar fetches
5. publish an event that `notification` receives

`party-registry` also syncs the customer to `legacy-crm`, which isn't on Dapr.

## Try it

With the apps running ([Set up](../../README.md#set-up)):

```bash
curl -s -X POST localhost:8080/tmf-api/partyManagement/v5/individual \
  -H 'content-type: application/json' \
  -d '{"givenName":"John","familyName":"Smith","contactMedium":[{"mediumType":"email","emailAddress":"john.smith@example.com"}]}'
```

The response is a TMF632 `Individual` with an ID like `IND-3f9a1c` and status
`initialized`.

In the Dev Dashboard, **Applications → party-api** shows the app, its sidecar and the
components the sidecar loaded from YAML.

![party-api detail: application and sidecar status, loaded components](../../docs/dashboard/d1-app-party-api.png)

**Logs → party-registry**, with **DAPRD** selected and the new ID in the search box, shows
each call `party-registry`'s sidecar received for that customer and its call to
`legacy-crm`, all with one trace ID.

![party-registry sidecar logs for the new customer ID, one trace ID](../../docs/dashboard/d1-logs-party-registry.png)

Next: [2. OAuth2 without writing OAuth code](../2-oauth2/README.md)
