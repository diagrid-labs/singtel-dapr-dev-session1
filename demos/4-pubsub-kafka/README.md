# 4. Swap Redis for Kafka, same code

The broker is chosen in YAML; the code stays the same.

**1. The publisher.** [`PartyEvents.java`](../../party-api/src/main/java/com/singtel/demo/party/PartyEvents.java)
sends events with `DaprMessagingTemplate`, which works like Spring's `KafkaTemplate`. It
names the component (`party-pubsub`) and the topic, never the broker.

**2. The subscriber.** [`IndividualEventController.java`](../../notification/src/main/java/com/singtel/demo/notification/IndividualEventController.java)
is a normal `@PostMapping`. [`subscription.yaml`](../../resources/common/subscription.yaml)
tells `notification`'s sidecar to deliver `tmf632.individual` events to it. No Kafka or
Redis library in the app. **Subscriptions** in the dashboard shows this wiring.

![Subscriptions page: notification subscribed to tmf632.individual](../../docs/dashboard/d4-subscriptions.png)

**3. Publish through Redis.** On the **Subscriptions** row, click **Publish** and send:

```json
{"eventType":"IndividualCreateEvent","event":{"individual":{"id":"IND-dashboard","status":"initialized"}}}
```

**Logs → notification**, search `IND-dashboard`: the event arrived.

![notification logs: the event published from the dashboard arrived](../../docs/dashboard/d4-logs-notification.png)

**4. Switch to Kafka.**

```bash
dapr stop -f dapr.yaml
dapr run -f dapr.kafka.yaml
```

**Components** now shows `party-pubsub` as `pubsub.kafka`, loaded by the same apps.

![Components page: party-pubsub is now pubsub.kafka](../../docs/dashboard/d4-components-kafka.png)

Publish again with a new ID, such as `IND-kafka`. It arrives the same way, through Kafka.

![notification logs: the event arrived through Kafka](../../docs/dashboard/d4-logs-kafka.png)

**What changed:** [`resources/redis/pubsub.yaml`](../../resources/redis/pubsub.yaml) and
[`resources/kafka/pubsub.yaml`](../../resources/kafka/pubsub.yaml) have the same name and
differ only in `type` and connection details. The two run files differ by one line. The
Kafka producer config from [before](../../docs/before-dapr.md#publishing-events-to-kafka) is
gone from the app.

Previous: [3](../3-resiliency/README.md) · Next: [5. Testing with Testcontainers](../5-testing/README.md)
