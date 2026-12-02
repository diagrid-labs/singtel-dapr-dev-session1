package com.singtel.demo.notification;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

/**
 * Receives TMF632 Individual events and "sends" customer emails (logs them). The route is
 * wired by a declarative Subscription, so there is no Dapr or Kafka code here: the same
 * class works whether the broker is Redis, Kafka or anything else.
 */
@RestController
public class IndividualEventController {
  private static final Logger log = LoggerFactory.getLogger(IndividualEventController.class);

  private final List<Map<String, Object>> received = new CopyOnWriteArrayList<>();

  @PostMapping("/events/individual")
  public Mono<Void> onEvent(@RequestBody Map<String, Object> cloudEvent) {
    if (cloudEvent.get("data") instanceof Map<?, ?> m) {
      @SuppressWarnings("unchecked") Map<String, Object> event = (Map<String, Object>) m;
      received.add(event);
      log.info("{} -> {}", event.get("eventType"), emailFor(event));
    }
    return Mono.empty();
  }

  @GetMapping("/events")
  public List<Map<String, Object>> events() {
    return received;
  }

  private static String emailFor(Map<String, Object> event) {
    Map<?, ?> individual = (Map<?, ?>) ((Map<?, ?>) event.get("event")).get("individual");
    Object id = individual.get("id");
    Object status = individual.get("status");
    if ("IndividualCreateEvent".equals(event.get("eventType"))) {
      return "verification email for " + id + ": POST /tmf-api/partyManagement/v5/individual/" + id + "/verifyEmail";
    }
    return "status email for " + id + ": your account is " + status;
  }
}
