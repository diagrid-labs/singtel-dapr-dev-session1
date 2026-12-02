# 7. What the sidecar costs

A call through Dapr passes through two sidecars. To measure what that adds:

```bash
python3 scripts/hop-benchmark.py
```

[`hop-benchmark.py`](../../scripts/hop-benchmark.py) calls `party-registry` 2,000 times
directly and 2,000 times through the sidecars, and prints the percentiles. On a laptop the
sidecars add about 0.1 ms at p50 and under 1 ms at p99.

**Compare the two in Zipkin.** Open this link, click **Run Query**, then the **Start Time**
header:

```
http://localhost:9411/zipkin/?serviceName=party-registry&spanName=http%20get%20%2Factuator%2Fhealth
```

| Spans | Root | What it is |
|---|---|---|
| 1 | `party-registry: http get /actuator/health` | Direct call: only the app's work |
| 3 | `notification: calllocal/party-registry/actuator/health` | Same call through both sidecars |

**Show** one of each. The app's bar is the same in both; in the 3-span trace, the space
around it is the sidecars. For the end-to-end difference, use the script's numbers, since
the script itself isn't traced.

**In a cluster.** The [Dapr 1.19 performance results](https://docs.dapr.io/operations/performance-and-scalability/perf-results/)
measure HTTP service invocation on AKS at 1,000 requests a second for one minute: a round
trip through both sidecars took about 1.9 ms at p90 and 2.7 ms at p99.

![Dapr 1.19 HTTP service invocation latency by percentile, in milliseconds](../../docs/perf/duration_breakdown.png)

The p95 point at 0 is a gap in the published data.

| CPU | Memory |
|---|---|
| ![CPU: app about 40 millicores, sidecar about 4](../../docs/perf/resource_cpu.png) | ![Memory: app about 14 MB, sidecar about 44 MB](../../docs/perf/resource_memory.png) |

The sidecar used about 4 millicores and 44 MB. The test app is a small Go program; a Spring
Boot app usually uses hundreds of MB.

Previous: [6](../6-tracing/README.md)
