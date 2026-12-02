# 6. Tracing without tracing code

One trace across every service, with no tracing code in the apps.

**1. Create a customer** ([demo 1](../1-before-and-after/README.md), step 3).

**2. Find the trace in Zipkin.** Open this link, which filters out the dashboard's
`/v1.0/metadata` noise, and click **Run Query**:

```
http://localhost:9411/zipkin/?serviceName=party-api&spanName=http%20post%20%2Ftmf-api%2Fpartymanagement%2Fv5%2Findividual
```

Click the **Start Time** header to put the newest first, then **Show** on the top row
(about 23 spans). Each bar is a span, indented under the one that called it.

**3. Follow the hops.** The call crosses three services, and the last one isn't on Dapr:

![party-api calls party-registry sidecar to sidecar; party-registry's sidecar then calls legacy-crm, which is not on Dapr but has Spring Boot tracing. All of it is one trace.](../../docs/tracing-paths.png)

The name before the colon is who recorded the row:

| Row in Zipkin | What it is |
|---|---|
| `party-api: calllocal/party-registry/persons/IND-…` | Hop 1: `party-api`'s sidecar calls `party-registry` |
| `party-registry: calllocal/legacy-crm/customers/IND-…` | Hop 2: `party-registry`'s sidecar calls `legacy-crm` |
| `legacy-crm: http put /customers/{id}` | `legacy-crm`'s own span, no sidecar, same trace |

`legacy-crm` joins the trace because it already uses Spring Boot tracing and passes the
`traceparent` header on. Any service that does the same stays in the trace.

![Zipkin trace of one create call](../../docs/dashboard/d6-zipkin-trace.png)

**Where it's configured.** The sidecars' tracing is one block in
[`config/default.yaml`](../../config/default.yaml).
[`config/party-api.yaml`](../../config/party-api.yaml) repeats it next to the OAuth2
pipeline, because each sidecar loads one configuration file. The Spring spans come from
Spring Boot's tracing starter. Sending traces elsewhere, such as over OTLP to Elastic or
Dynatrace, is a configuration change
([Dapr tracing docs](https://docs.dapr.io/operations/observability/tracing/)).

Previous: [5](../5-testing/README.md) · Next: [7. What the sidecar costs](../7-sidecar-cost/README.md)
