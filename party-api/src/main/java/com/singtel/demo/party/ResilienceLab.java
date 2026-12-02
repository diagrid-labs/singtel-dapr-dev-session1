package com.singtel.demo.party;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

/**
 * Demo-only: backs the buttons on /resilience.html. Each scenario breaks party-registry on
 * purpose, calls it through this app's sidecar the same way {@link Downstream} does, puts
 * party-registry back, and returns the evidence: what the caller saw, what actually reached
 * party-registry, the sidecar's resiliency counters and the sidecar's own log lines.
 */
@RestController
@RequestMapping("/lab")
public class ResilienceLab {
  private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST = new ParameterizedTypeReference<>() {};
  private static final Pattern LOG_TIME = Pattern.compile("time=\"([^\"]+)\"");
  private static final Pattern LOG_LEVEL = Pattern.compile("level=(\\w+)");
  private static final Pattern LOG_MSG = Pattern.compile("msg=\"((?:[^\"\\\\]|\\\\.)*)\"");

  private final RestClient sidecar;
  private final RestClient registry;
  private final RestClient metrics;
  /** The scenario running now, so the page can show its calls while they happen. */
  private volatile Run current;

  public ResilienceLab(RestClient.Builder builder,
                       @Value("${dapr.http.endpoint}") String daprHttp,
                       @Value("${lab.registry-url:http://localhost:8081}") String registryUrl,
                       @Value("${lab.sidecar-metrics-url:http://localhost:9095}") String metricsUrl) {
    var factory = new BufferingClientHttpRequestFactory(new JdkClientHttpRequestFactory());
    this.sidecar = builder.clone().baseUrl(daprHttp).requestFactory(factory).build();
    this.registry = builder.clone().baseUrl(registryUrl).build();
    this.metrics = builder.clone().baseUrl(metricsUrl).build();
  }

  @PostMapping("/retry")
  public Map<String, Object> retry() {
    return scenario("failNext=2", run -> run.call("LAB-" + shortId()));
  }

  @PostMapping("/timeout")
  public Map<String, Object> timeout() {
    return scenario("delayMs=3000", run -> run.call("LAB-" + shortId()));
  }

  /** Five calls while party-registry is down: the breaker opens and the last calls fail fast. */
  @PostMapping("/breaker/trip")
  public Map<String, Object> breakerTrip() {
    return scenario("failNext=100", run -> {
      for (int i = 0; i < 5; i++) {
        run.call("LAB-BREAKER");
      }
    });
  }

  /** party-registry is healthy again; once the breaker's 15s are up, one call closes it. */
  @PostMapping("/breaker/recover")
  public Map<String, Object> breakerRecover() {
    return scenario("", run -> run.call("LAB-BREAKER"));
  }

  private Map<String, Object> scenario(String chaos, java.util.function.Consumer<Run> body) {
    Map<String, Double> before = counters();
    long start = System.currentTimeMillis();
    Run run = new Run(start);
    current = run;
    if (!chaos.isEmpty()) {
      run.did.add("curl -X POST 'localhost:8081/chaos?" + chaos + "'");
    }
    try {
      registry.post().uri("/chaos?" + chaos).retrieve().toBodilessEntity();
      body.accept(run);
    } finally {
      registry.post().uri("/chaos").retrieve().toBodilessEntity();
    }
    if (!chaos.isEmpty()) {
      run.did.add("curl -X POST localhost:8081/chaos");
    }
    Map<String, Double> after = counters();

    Map<String, Object> out = new LinkedHashMap<>();
    out.put("start", start);
    out.put("did", run.did);
    out.put("caller", run.results);
    out.put("registry", registryCalls(run.ids, start));
    out.put("retriesFired", after.getOrDefault("retry", 0d) - before.getOrDefault("retry", 0d));
    out.put("timeoutsFired", after.getOrDefault("timeout", 0d) - before.getOrDefault("timeout", 0d));
    out.put("breaker", breakerState());
    out.put("sidecarLog", sidecarLog(start));
    return out;
  }

  /** What the running scenario has done so far: polled by the page every few hundred ms. */
  @GetMapping("/live")
  public Map<String, Object> live() {
    Run run = current;
    if (run == null) {
      return Map.of();
    }
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("start", run.start);
    out.put("did", run.did);
    out.put("caller", run.results);
    out.put("registry", registryCalls(run.ids, run.start));
    out.put("sidecarLog", sidecarLog(run.start));
    return out;
  }

  private final class Run {
    final long start;
    final List<Map<String, Object>> results = new CopyOnWriteArrayList<>();
    final List<String> ids = new CopyOnWriteArrayList<>();
    final List<String> did = new CopyOnWriteArrayList<>();

    Run(long start) {
      this.start = start;
    }

    void call(String id) {
      if (!ids.contains(id)) {
        ids.add(id);
      }
      did.add("curl -X PUT localhost:3500/v1.0/invoke/party-registry/method/persons/" + id);
      long t0 = System.currentTimeMillis();
      ResponseEntity<String> res = sidecar.put().uri("/persons/{id}", id)
          .header("dapr-app-id", "party-registry")
          .body(Map.of("givenName", "Lab", "familyName", "Demo"))
          .retrieve()
          .onStatus(s -> true, (req, resp) -> { })
          .toEntity(String.class);
      long t1 = System.currentTimeMillis();
      String body = res.getBody() == null ? "" : res.getBody();
      results.add(Map.of(
          "status", res.getStatusCode().value(),
          "ms", t1 - t0,
          "at", t0 - start,
          "breakerOpen", body.contains("circuit breaker is open")));
    }
  }

  private List<Map<String, Object>> registryCalls(List<String> ids, long start) {
    List<Map<String, Object>> out = new ArrayList<>();
    for (String id : ids) {
      List<Map<String, Object>> calls = registry.get().uri("/chaos/calls?contains={id}", "person " + id)
          .retrieve().body(LIST);
      for (Map<String, Object> c : calls == null ? List.<Map<String, Object>>of() : calls) {
        long at = ((Number) c.get("at")).longValue();
        if (at >= start) {
          out.add(Map.of("at", at - start, "call", c.get("call"), "result", c.get("result")));
        }
      }
    }
    return out;
  }

  /** dapr_resiliency_activations_total for calls to party-registry, keyed by policy. */
  private Map<String, Double> counters() {
    Map<String, Double> out = new LinkedHashMap<>();
    for (String line : metricLines("dapr_resiliency_activations_total{")) {
      Matcher m = Pattern.compile("policy=\"(\\w+)\"").matcher(line);
      if (m.find()) {
        out.merge(m.group(1), value(line), Double::sum);
      }
    }
    return out;
  }

  private String breakerState() {
    for (String line : metricLines("dapr_resiliency_cb_state{")) {
      Matcher m = Pattern.compile("status=\"([\\w-]+)\"").matcher(line);
      if (m.find() && value(line) == 1d) {
        return m.group(1);
      }
    }
    return "closed";
  }

  private List<String> metricLines(String prefix) {
    try {
      String text = metrics.get().uri("/metrics").retrieve().body(String.class);
      return text == null ? List.of() : text.lines()
          .filter(l -> l.startsWith(prefix) && l.contains("target=\"app_party-registry\""))
          .toList();
    } catch (RuntimeException e) {
      return List.of();
    }
  }

  private static double value(String metricLine) {
    return Double.parseDouble(metricLine.substring(metricLine.lastIndexOf(' ') + 1));
  }

  /** The sidecar's resiliency log lines since the scenario started, from `dapr run`'s log file. */
  private static List<Map<String, String>> sidecarLog(long start) {
    try (Stream<Path> files = Files.list(Path.of(".dapr", "logs"))) {
      Path latest = files.filter(p -> p.getFileName().toString().contains("_daprd_"))
          .max(Comparator.comparing(p -> p.toFile().lastModified())).orElse(null);
      if (latest == null) {
        return List.of();
      }
      List<Map<String, String>> out = new ArrayList<>();
      for (String line : Files.readAllLines(latest)) {
        if (!line.contains("processing operation") && !line.contains("Circuit breaker")) {
          continue;
        }
        Matcher t = LOG_TIME.matcher(line);
        Matcher l = LOG_LEVEL.matcher(line);
        Matcher m = LOG_MSG.matcher(line);
        if (t.find() && l.find() && m.find()
            && OffsetDateTime.parse(t.group(1)).toInstant().toEpochMilli() >= start) {
          out.add(Map.of("level", l.group(1), "msg", m.group(1).replace("\\\"", "\"")));
        }
      }
      return out;
    } catch (IOException | RuntimeException e) {
      return List.of();
    }
  }

  private static String shortId() {
    return UUID.randomUUID().toString().substring(0, 6);
  }
}
