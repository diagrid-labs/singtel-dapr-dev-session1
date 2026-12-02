package com.singtel.demo.registry;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * Internal customer master: a downstream domain API that is not TMF. WebFlux, with no Dapr
 * library: it syncs new customers to the legacy CRM with a plain HTTP call to its own sidecar.
 *
 * <p>Writes are PUTs keyed by the caller's ID, so a retried call (from Dapr resiliency or
 * a workflow replay) does no harm. The /chaos endpoint makes it fail or slow down on demand.
 */
@RestController
public class PersonController {
  private static final Logger log = LoggerFactory.getLogger(PersonController.class);

  record Person(String id, String givenName, String familyName,
                List<Map<String, Object>> contactMedia, List<String> roles) {}

  private final Map<String, Person> persons = new ConcurrentHashMap<>();
  private final AtomicInteger failNext = new AtomicInteger();
  private final AtomicLong delayMs = new AtomicLong();
  // Recent calls, so the resilience lab page can show what actually reached this service.
  private final java.util.Deque<Map<String, Object>> calls = new java.util.concurrent.ConcurrentLinkedDeque<>();
  private final WebClient crm;

  public PersonController(WebClient.Builder builder,
                          @Value("${dapr.http.endpoint:http://localhost:3501}") String sidecar) {
    this.crm = builder.baseUrl(sidecar + "/v1.0/invoke/legacy-crm/method").build();
  }

  @PutMapping("/persons/{id}")
  public Mono<ResponseEntity<Object>> putPerson(@PathVariable String id, @RequestBody Map<String, String> body) {
    boolean[] created = {false};
    return guarded("PUT person " + id, () -> persons.computeIfAbsent(id, k -> {
      created[0] = true;
      return new Person(k, body.get("givenName"), body.get("familyName"),
          new CopyOnWriteArrayList<>(), new CopyOnWriteArrayList<>());
    })).flatMap(res -> created[0] && res.getStatusCode().is2xxSuccessful() ? syncToCrm(id, body).thenReturn(res) : Mono.just(res));
  }

  /** A new customer is copied to the legacy CRM, a service without a Dapr sidecar. */
  private Mono<Void> syncToCrm(String id, Map<String, String> body) {
    return crm.put().uri("/customers/{id}", id).bodyValue(body).retrieve().toBodilessEntity()
        .doOnSuccess(r -> log.info("synced {} to legacy-crm", id))
        .onErrorResume(e -> {
          log.warn("legacy-crm sync for {} failed: {}", id, e.getMessage());
          return Mono.empty();
        })
        .then();
  }

  @PutMapping("/persons/{id}/contact-media/{mediumType}")
  public Mono<ResponseEntity<Object>> putContactMedium(@PathVariable String id, @PathVariable String mediumType,
                                                       @RequestBody Map<String, Object> medium) {
    return guarded("PUT contact medium " + mediumType + " " + id, () -> {
      Person p = existing(id);
      p.contactMedia().removeIf(m -> mediumType.equals(m.get("mediumType")));
      p.contactMedia().add(medium);
      return p;
    });
  }

  @PutMapping("/persons/{id}/roles/{role}")
  public Mono<ResponseEntity<Object>> putRole(@PathVariable String id, @PathVariable String role) {
    return guarded("PUT role " + role + " " + id, () -> {
      Person p = existing(id);
      if (!p.roles().contains(role)) {
        p.roles().add(role);
      }
      return p;
    });
  }

  @DeleteMapping("/persons/{id}")
  public Mono<ResponseEntity<Object>> deletePerson(@PathVariable String id) {
    return guarded("DELETE person " + id, () -> {
      persons.remove(id);
      return Map.of("deleted", id);
    });
  }

  @GetMapping("/persons/{id}")
  public Mono<ResponseEntity<Object>> getPerson(@PathVariable String id) {
    return guarded("GET person " + id, () -> existing(id));
  }

  /** e.g. POST /chaos?failNext=2 or POST /chaos?delayMs=3000 ; POST /chaos resets. */
  @PostMapping("/chaos")
  public Map<String, Object> chaos(@RequestParam(defaultValue = "0") int failNext,
                                   @RequestParam(defaultValue = "0") long delayMs) {
    this.failNext.set(failNext);
    this.delayMs.set(delayMs);
    return Map.of("failNext", failNext, "delayMs", delayMs);
  }

  /** Calls received whose description contains the given text, oldest first. */
  @GetMapping("/chaos/calls")
  public List<Map<String, Object>> calls(@RequestParam String contains) {
    return calls.stream().filter(c -> c.get("call").toString().contains(contains)).toList();
  }

  private void record(String what, String result) {
    calls.addLast(Map.of("at", System.currentTimeMillis(), "call", what, "result", result));
    while (calls.size() > 500) {
      calls.pollFirst();
    }
  }

  private Person existing(String id) {
    Person p = persons.get(id);
    if (p == null) {
      throw new IllegalStateException("unknown person " + id);
    }
    return p;
  }

  private Mono<ResponseEntity<Object>> guarded(String what, java.util.function.Supplier<Object> op) {
    if (failNext.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
      log.warn("{} -> 503 (chaos)", what);
      record(what, "503 (chaos)");
      return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
          .body(Map.of("error", "party registry unavailable")));
    }
    try {
      Object result = op.get();
      log.info("{} -> 200", what);
      long delay = delayMs.get();
      record(what, delay > 0 ? "slow: answers after " + delay + "ms (chaos delay)" : "200");
      return Mono.just(ResponseEntity.ok(result)).delayElement(Duration.ofMillis(delay));
    } catch (IllegalStateException e) {
      log.warn("{} -> 404 ({})", what, e.getMessage());
      record(what, "404");
      return Mono.just(ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage())));
    }
  }
}
