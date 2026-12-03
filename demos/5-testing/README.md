# 5. Testing with Testcontainers, locally and in CI

An integration test can run the app against a Dapr sidecar, started by Testcontainers.
Docker is the only requirement: no mocks, no `dapr init`, no Dapr CLI. The same test runs
on a laptop and in CI.

## How it works

[`DaprTestContainersConfig.java`](../../notification/src/test/java/com/singtel/demo/notification/DaprTestContainersConfig.java)
declares the sidecar as a Spring bean, using `dapr-spring-boot-starter`:

```java
@Bean
@ServiceConnection
public DaprContainer daprContainer() {
  return new DaprContainer(image("daprd", DAPR_RUNTIME_IMAGE_TAG))   // daprio/daprd:1.19.1
      .withPlacementImage(image("placement", DAPR_PLACEMENT_IMAGE_TAG))
      .withSchedulerImage(image("scheduler", DAPR_SCHEDULER_IMAGE_TAG))
      .withAppName("notification")
      .withComponent(new Component("party-pubsub", "pubsub.in-memory", "v1", Map.of()))
      .withSubscription(new Subscription("individual-events", "party-pubsub",
          "tmf632.individual", "/events/individual"))
      .withAppPort(APP_PORT)
      ...
}
```

- `@ServiceConnection` points the app's Dapr client at the container, so the test has no
  URLs or ports.
- Components are Java objects. An in-memory broker stands in for Kafka under the same
  `party-pubsub` name, so the app code doesn't change.
- A Kafka or RabbitMQ container can be added as another bean and wired in as the pub/sub
  component.

**What the test checks.** [`IndividualEventTest.java`](../../notification/src/test/java/com/singtel/demo/notification/IndividualEventTest.java)
starts the `notification` app and the sidecar, publishes an `IndividualCreateEvent` through
the sidecar, and checks that the app's controller received it. Everything on that path is
the same as in production: the Dapr client, the sidecar, the subscription routing and the
app's HTTP handler. Only the broker is replaced, by an in-memory one. If the subscription,
the route or the event handling were wrong, the test would fail.

## Try it

```bash
mvn -pl notification test
```

Testcontainers starts the sidecar before the test and removes it afterwards. The build ends
with `BUILD SUCCESS`.

## In CI

[`.github/workflows/test.yaml`](../../.github/workflows/test.yaml) runs the same test on
every push:

```yaml
- uses: actions/setup-java@v4
  with:
    distribution: temurin
    java-version: "17"
    cache: maven
- name: Run the Dapr integration test
  run: mvn -B -pl notification test
```

The runner only needs Docker. Any CI agent with Docker works the same way, including
Bamboo, as one script task running the same command.

Previous: [4](../4-pubsub-kafka/README.md) · Next: [6. Tracing without tracing code](../6-tracing/README.md)
