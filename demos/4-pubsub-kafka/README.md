# 4. Swap Redis for Kafka, same code

The app publishes and receives events without a broker library. Which broker carries them
is a YAML file, so moving from Redis to Kafka is a configuration change.

## How it works

[`PartyEvents.java`](../../party-api/src/main/java/com/singtel/demo/party/PartyEvents.java)
publishes with `DaprMessagingTemplate`, which works like Spring's `KafkaTemplate`. It names
the pub/sub component, `party-pubsub`, and the topic, never the broker.

On the other side, [`IndividualEventController.java`](../../notification/src/main/java/com/singtel/demo/notification/IndividualEventController.java)
is a normal `@PostMapping`. [`subscription.yaml`](../../resources/common/subscription.yaml)
tells `notification`'s sidecar to deliver `tmf632.individual` events to it. There is no
Kafka or Redis library in `notification`.

The broker is set by [`resources/redis/pubsub.yaml`](../../resources/redis/pubsub.yaml) or
[`resources/kafka/pubsub.yaml`](../../resources/kafka/pubsub.yaml). Both are named
`party-pubsub` and differ only in `type` and connection details. `dapr.yaml` loads the
Redis one and `dapr.kafka.yaml` the Kafka one; that's the only difference between them.

![Subscriptions page: notification subscribed to tmf632.individual](../../docs/dashboard/d4-subscriptions.png)

## Try it

In the Dev Dashboard, on the **Subscriptions** row, click **Publish** and send:

```json
{"eventType":"IndividualCreateEvent","event":{"individual":{"id":"IND-dashboard","status":"initialized"}}}
```

**Logs → notification**, search `IND-dashboard`: the event arrived through Redis.

![notification logs: the event published from the dashboard arrived](../../docs/dashboard/d4-logs-notification.png)

Switch to Kafka:

```bash
dapr stop -f dapr.yaml
dapr run -f dapr.kafka.yaml
```

**Components** now shows `party-pubsub` as `pubsub.kafka`, loaded by the same apps.

![Components page: party-pubsub is now pubsub.kafka](../../docs/dashboard/d4-components-kafka.png)

Publish again with a new ID, such as `IND-kafka`. It arrives the same way, now through
Kafka.

![notification logs: the event arrived through Kafka](../../docs/dashboard/d4-logs-kafka.png)

## What it replaces

The Kafka producer config in each service: see
[before](../../docs/before-dapr.md#publishing-events-to-kafka).

Previous: [3](../3-resiliency/README.md) · Next: [5. Testing with Testcontainers](../5-testing/README.md)
