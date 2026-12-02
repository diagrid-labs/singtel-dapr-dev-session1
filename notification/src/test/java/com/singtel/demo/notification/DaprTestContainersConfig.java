package com.singtel.demo.notification;

import io.dapr.testcontainers.Component;
import io.dapr.testcontainers.DaprContainer;
import io.dapr.testcontainers.Subscription;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import static io.dapr.testcontainers.DaprContainerConstants.DAPR_PLACEMENT_IMAGE_TAG;
import static io.dapr.testcontainers.DaprContainerConstants.DAPR_RUNTIME_IMAGE_TAG;
import static io.dapr.testcontainers.DaprContainerConstants.DAPR_SCHEDULER_IMAGE_TAG;

/**
 * Starts daprd in Docker for the test, with an in-memory broker standing in for
 * Kafka. No `dapr init`, no workstation setup: Docker is the only prerequisite.
 * The sidecar, placement and scheduler run the same Dapr runtime version as `dapr run`. A
 * custom daprd build (for example one with your own middleware) is another image name here.
 */
@TestConfiguration(proxyBeanMethods = false)
public class DaprTestContainersConfig {
  static final int APP_PORT = 18082;
  static final String DAPR_VERSION = "1.19.1";

  @Bean
  @ServiceConnection
  public DaprContainer daprContainer() {
    Testcontainers.exposeHostPorts(APP_PORT);
    return new DaprContainer(image("daprd", DAPR_RUNTIME_IMAGE_TAG))
        .withPlacementImage(image("placement", DAPR_PLACEMENT_IMAGE_TAG))
        .withSchedulerImage(image("scheduler", DAPR_SCHEDULER_IMAGE_TAG))
        .withAppName("notification")
        .withComponent(new Component("party-pubsub", "pubsub.in-memory", "v1", Map.of()))
        .withSubscription(new Subscription("individual-events", "party-pubsub",
            "tmf632.individual", "/events/individual"))
        .withAppPort(APP_PORT)
        .withAppChannelAddress("host.testcontainers.internal")
        // The sidecar can start before Spring is listening; with health checks it subscribes
        // once the app reports healthy instead of trying once at startup.
        .withAppHealthCheckPath("/actuator/health");
  }

  // The SDK only accepts its own default tag unless another image is declared compatible.
  private static DockerImageName image(String name, String sdkDefault) {
    return DockerImageName.parse("daprio/" + name + ":" + DAPR_VERSION)
        .asCompatibleSubstituteFor(sdkDefault);
  }
}
