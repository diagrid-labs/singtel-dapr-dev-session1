# 6. Tracing without tracing code

One request produces one trace across every service it touches, including a service that
isn't on Dapr. The apps contain no tracing code.

## How it works

Each sidecar records a span for every call it handles and passes the trace ID on in the
`traceparent` header. The Spring apps add their own spans through Spring Boot's tracing
starter. Both send to Zipkin, and the shared trace ID joins them into one trace.

A service without a sidecar joins the same trace if it is already instrumented and passes
`traceparent` on. Here, `legacy-crm` isn't on Dapr but uses Spring Boot tracing.
`party-registry` reaches it through its sidecar using an HTTPEndpoint,
[`legacy-crm-endpoint.yaml`](../../resources/common/legacy-crm-endpoint.yaml), which maps the
name `legacy-crm` to its URL:

![party-api calls party-registry sidecar to sidecar; party-registry's sidecar then calls legacy-crm, which is not on Dapr but has Spring Boot tracing. All of it is one trace.](../../docs/tracing-paths.png)

The sidecars' tracing is one block in [`config/default.yaml`](../../config/default.yaml).
[`config/party-api.yaml`](../../config/party-api.yaml) repeats it next to the OAuth2
pipeline, because each sidecar loads one configuration file. Sending traces somewhere else,
such as over OTLP to Elastic or Dynatrace, is a configuration change
([Dapr tracing docs](https://docs.dapr.io/operations/observability/tracing/)).

## Try it

Create a customer ([demo 1](../1-before-and-after/README.md)), then open this Zipkin search
and click **Run Query**:

```
http://localhost:9411/zipkin/?serviceName=party-api&spanName=http%20post%20%2Ftmf-api%2Fpartymanagement%2Fv5%2Findividual
```

Sort by **Start Time** and click **Show** on the newest trace, about 23 spans. Each row is
`service: span name`, indented under the span that caused it. These three rows are the
hops in the diagram:

| Row in Zipkin | What it is |
|---|---|
| `party-api: calllocal/party-registry/persons/IND-…` | Hop 1: `party-api`'s sidecar calls `party-registry` |
| `party-registry: calllocal/legacy-crm/customers/IND-…` | Hop 2: `party-registry`'s sidecar calls `legacy-crm` |
| `legacy-crm: http put /customers/{id}` | `legacy-crm`'s own span, no sidecar, same trace |

The same trace also holds the `identity-api` login call and the event to `notification`.

![Zipkin trace of one create call](../../docs/dashboard/d6-zipkin-trace.png)

Previous: [5](../5-testing/README.md) · Next: [7. What the sidecar costs](../7-sidecar-cost/README.md)
