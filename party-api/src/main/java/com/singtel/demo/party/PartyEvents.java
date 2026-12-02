package com.singtel.demo.party;

import com.singtel.demo.party.Tmf632.EventPayload;
import com.singtel.demo.party.Tmf632.Individual;
import com.singtel.demo.party.Tmf632.IndividualEvent;
import io.dapr.client.DaprClient;
import io.dapr.spring.messaging.DaprMessagingTemplate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

/**
 * Publishes TMF632 events with DaprMessagingTemplate, used like KafkaTemplate.
 * Which broker sits behind "party-pubsub" is a YAML decision.
 */
@Component
public class PartyEvents {
  static final String PUBSUB = "party-pubsub";
  static final String TOPIC = "tmf632.individual";

  private final DaprMessagingTemplate<IndividualEvent> messaging;

  public PartyEvents(DaprMessagingTemplate<IndividualEvent> messaging) {
    this.messaging = messaging;
  }

  public void publish(String eventType, Individual individual) {
    messaging.send(TOPIC, new IndividualEvent(UUID.randomUUID().toString(), eventType,
        OffsetDateTime.now().toString(), new EventPayload(individual)));
  }

  @Configuration
  static class MessagingConfig {
    @Bean
    DaprMessagingTemplate<IndividualEvent> partyMessaging(DaprClient dapr) {
      return new DaprMessagingTemplate<>(dapr, PUBSUB, true);
    }
  }
}
