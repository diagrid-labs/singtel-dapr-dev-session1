#!/usr/bin/env python3
"""Same HTTP call, with and without Dapr: what the sidecars add.

Calls party-registry's health endpoint directly, then the same endpoint through a Dapr
sidecar (service invocation, so the call passes through both sidecars), and prints the
latency percentiles side by side. Run it while `dapr run -f dapr.yaml` is up.

    python3 scripts/hop-benchmark.py            # 2,000 calls each
    python3 scripts/hop-benchmark.py -n 5000

It goes through notification's sidecar (port 3502), which has no OAuth middleware, so
the numbers are the invocation itself.
"""
import argparse
import http.client
import time


def run(port, path, n, warmup):
    conn = http.client.HTTPConnection("localhost", port)
    times = []
    for i in range(n + warmup):
        start = time.perf_counter()
        conn.request("GET", path)
        resp = conn.getresponse()
        resp.read()
        took = (time.perf_counter() - start) * 1000
        if resp.status >= 300:
            raise SystemExit(f"GET localhost:{port}{path} returned {resp.status}. Is the stack running?")
        if i >= warmup:
            times.append(took)
    times.sort()
    return {p: times[int(len(times) * p / 100) - 1] for p in (50, 90, 99)}


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("-n", type=int, default=2000, help="calls per run (default 2000)")
    ap.add_argument("--warmup", type=int, default=200)
    args = ap.parse_args()

    print(f"{args.n} calls each, after {args.warmup} warm-up calls\n")
    direct = run(8081, "/actuator/health", args.n, args.warmup)
    dapr = run(3502, "/v1.0/invoke/party-registry/method/actuator/health", args.n, args.warmup)

    rows = [("Direct call, no Dapr", direct),
            ("Through both sidecars", dapr),
            ("Added by Dapr", {p: dapr[p] - direct[p] for p in direct})]
    print(f"{'':24}{'p50':>10}{'p90':>10}{'p99':>10}")
    for name, r in rows:
        print(f"{name:24}" + "".join(f"{r[p]:>8.2f}ms" for p in (50, 90, 99)))


if __name__ == "__main__":
    main()
