# 5. Testing with Testcontainers, locally and in CI

A JUnit test that starts a Dapr sidecar with Testcontainers and
`dapr-spring-boot-starter`. Docker is all it needs: no mocks, no `dapr init`.

**1. The container setup.** [`DaprTestContainersConfig.java`](../../notification/src/test/java/com/singtel/demo/notification/DaprTestContainersConfig.java):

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

- The sidecar is a Spring bean. `@ServiceConnection` points the app's Dapr client at it, so
  the test has no URLs or ports.
- Components are Java objects. An in-memory broker stands in for Kafka under the same
  `party-pubsub` name, so the app doesn't know the difference.
- A Kafka or RabbitMQ container can be another bean, wired in as the pub/sub component.

**2. The test.** [`IndividualEventTest.java`](../../notification/src/test/java/com/singtel/demo/notification/IndividualEventTest.java)
publishes a TMF632 event through the sidecar and checks the controller received it.

```bash
mvn -pl notification test
```

`BUILD SUCCESS`. Testcontainers starts the sidecar before the test and removes it after.

**3. The same test in CI.** [`.github/workflows/test.yaml`](../../.github/workflows/test.yaml)
runs it on every push:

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
