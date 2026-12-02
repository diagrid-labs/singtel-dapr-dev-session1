# 3. Resiliency in YAML

Retries, timeouts and a circuit breaker without Resilience4j, set in
[`resiliency.yaml`](../../resources/common/resiliency.yaml) for every call to
`party-registry`.

| Field | What it does |
|---|---|
| `scopes: [party-api]` | Only `party-api`'s sidecar loads it, so it applies on the calling side. |
| `timeouts.downstream: 2s` | Each try is cancelled after 2 seconds and counts as a failure. |
| `policy: constant`, `duration: 500ms` | Wait 500 ms between tries. |
| `maxRetries: 3` | Up to 4 tries in total. Always set it: without it, Dapr retries forever. |
| `trip: consecutiveFailures >= 5` | After 5 failed tries in a row, the breaker opens. |
| `timeout: 15s` | While open, calls fail at once without reaching `party-registry`. |
| `maxRequests: 1` | After 15 seconds, one test call goes through. Success closes the breaker. |
| `targets.apps.party-registry` | Applies all of the above to calls to that app ID. |

Only `5xx` responses, timeouts and connection errors count as failures. A `4xx` is not
retried.

The Chaos Lab page, http://localhost:8080/resilience.html, makes `party-registry` fail on
purpose and then fixes it.

**1. Click "Fail 2 calls".** The caller gets `200`. `party-registry` got three calls: `503`,
`503`, `200`.

![Chaos Lab: fail 2 calls. Caller 200, registry got 503, 503, 200](../../docs/dashboard/d3-lab-retry.png)

In the dashboard, **Logs → party-api**, search `processing operation`: the sidecar logged
`Retrying in 500ms`, then `Recovered ... after 3 attempts`.

![Dashboard Logs: Retrying, then Recovered after 3 attempts](../../docs/dashboard/d3-logs-retry.png)

**2. Click "Take it down".** After 5 failures the breaker opens and the next calls fail at
once with `circuit breaker is open`. After 15 seconds a test call goes through and it
closes.

![Chaos Lab: take it down. The breaker opens, fails fast, then closes after 15s](../../docs/dashboard/d3-lab-breaker.png)

**Logs → party-api**, search `Circuit breaker`: closed, open, half-open, closed.

![Dashboard Logs: circuit breaker state changes](../../docs/dashboard/d3-logs-breaker.png)

**3. The policy.** **Resiliency** in the dashboard shows it, with its YAML. It replaces the
Resilience4j config in
[before](../../docs/before-dapr.md#retries-timeouts-and-circuit-breakers). Change it by
editing the file and restarting, with no rebuild.

![Resiliency page: timeout, retry and circuit breaker policies targeting party-registry](../../docs/dashboard/d3-resiliency.png)

Previous: [2](../2-oauth2/README.md) · Next: [4. Swap Redis for Kafka, same code](../4-pubsub-kafka/README.md)
