# 3. Resiliency in YAML

Retries, timeouts and circuit breakers are set in one YAML file instead of Resilience4j
config in each service. The platform team can set the policy once per target, and
changing it needs a restart, not a rebuild.

## How it works

[`resiliency.yaml`](../../resources/common/resiliency.yaml) applies to every call
`party-api` makes to `party-registry`:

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
retried. If you move retries to Dapr, remove them from Resilience4j, or one failure turns
into many retries.

## Try it

The Chaos Lab page, http://localhost:8080/resilience.html, makes `party-registry` fail on
purpose, calls it through `party-api`'s sidecar, then fixes it. The page is example code in
[`ResilienceLab.java`](../../party-api/src/main/java/com/singtel/demo/party/ResilienceLab.java).

**Fail 2 calls.** The caller gets `200`. `party-registry` received three calls: `503`,
`503`, `200`. The sidecar retried twice.

![Chaos Lab: fail 2 calls. Caller 200, registry got 503, 503, 200](../../docs/dashboard/d3-lab-retry.png)

The retries are in the sidecar's log, not the app's. In the Dev Dashboard, **Logs →
party-api**, search `processing operation`:

![Dashboard Logs: Retrying, then Recovered after 3 attempts](../../docs/dashboard/d3-logs-retry.png)

**Take it down.** After 5 failures the breaker opens, and the next calls fail at once with
`circuit breaker is open`. After 15 seconds a test call goes through and the breaker
closes.

![Chaos Lab: take it down. The breaker opens, fails fast, then closes after 15s](../../docs/dashboard/d3-lab-breaker.png)

**Logs → party-api**, search `Circuit breaker`, shows each state change. **Resiliency** shows
the policy and its YAML.

![Dashboard Logs: circuit breaker state changes](../../docs/dashboard/d3-logs-breaker.png)

![Resiliency page: timeout, retry and circuit breaker policies targeting party-registry](../../docs/dashboard/d3-resiliency.png)

## What it replaces

The Resilience4j annotations and config: see
[before](../../docs/before-dapr.md#retries-timeouts-and-circuit-breakers).

Previous: [2](../2-oauth2/README.md) · Next: [4. Swap Redis for Kafka, same code](../4-pubsub-kafka/README.md)
