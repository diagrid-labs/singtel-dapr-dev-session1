# 7. What the sidecar costs

A call through Dapr passes through two sidecars, the caller's and the target's. On a
laptop that adds about 0.1 ms at p50 and under 1 ms at p99. In the published Dapr 1.19
benchmark on AKS, a full round trip through both sidecars takes about 1.9 ms at p90 and
2.7 ms at p99.

## Try it

With the apps running:

```bash
python3 scripts/hop-benchmark.py
```

[`hop-benchmark.py`](../../scripts/hop-benchmark.py) calls `party-registry`'s health endpoint
2,000 times directly and 2,000 times through the sidecars, and prints the p50, p90 and p99
of each and the difference.

To see where the time goes, open this Zipkin search, click **Run Query** and sort by
**Start Time**:

```
http://localhost:9411/zipkin/?serviceName=party-registry&spanName=http%20get%20%2Factuator%2Fhealth
```

| Spans | Root | What it is |
|---|---|---|
| 1 | `party-registry: http get /actuator/health` | Direct call: only the app's work |
| 3 | `notification: calllocal/party-registry/actuator/health` | Same call through both sidecars |

In a 3-span trace, the innermost bar is the app's work, the same as in the direct call. The
space around it is the sidecars. The script itself isn't traced, so for the end-to-end
difference use the numbers it prints.

## The published benchmark

The [Dapr 1.19 performance results](https://docs.dapr.io/operations/performance-and-scalability/perf-results/)
call a small app at 1,000 requests a second for one minute, with a 1 KB payload, directly
and through the sidecars.

![Dapr 1.19 HTTP service invocation latency by percentile, in milliseconds](../../docs/perf/duration_breakdown.png)

Latency per call, from fastest to slowest. Most calls take under 2 ms. The p95 point at 0
is a gap in the published data.

| CPU | Memory |
|---|---|
| ![CPU: app about 40 millicores, sidecar about 4](../../docs/perf/resource_cpu.png) | ![Memory: app about 14 MB, sidecar about 44 MB](../../docs/perf/resource_memory.png) |

The sidecar used about 4 millicores of CPU and 44 MB of memory. The test app is a small Go
program; a Spring Boot app usually uses hundreds of MB.

Previous: [6](../6-tracing/README.md)
