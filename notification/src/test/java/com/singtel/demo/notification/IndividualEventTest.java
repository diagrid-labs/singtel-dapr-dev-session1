package com.singtel.demo.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.dapr.client.DaprClient;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Publishes a TMF632 event through a Dapr sidecar and checks the app receives it. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
    properties = "server.port=" + DaprTestContainersConfig.APP_PORT)
@Import(DaprTestContainersConfig.class)
class IndividualEventTest {

  @Autowired DaprClient dapr;
  @Autowired IndividualEventController controller;

  @Test
  void receivesIndividualCreateEvent() {
    var event = Map.of(
        "eventType", "IndividualCreateEvent",
        "event", Map.of("individual", Map.of("id", "IND-test", "status", "initialized")));

    // The sidecar only delivers once it has seen the app; retry the publish-and-check loop.
    await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofSeconds(1)).untilAsserted(() -> {
      dapr.publishEvent("party-pubsub", "tmf632.individual", event).block();
      assertThat(controller.events())
          .anySatisfy(e -> assertThat(e).containsEntry("eventType", "IndividualCreateEvent"));
    });
  }
}
