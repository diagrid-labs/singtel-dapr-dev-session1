# Dapr for Spring Boot developers: a TMF632 example

One TM Forum API built with Spring Boot and [Dapr](https://dapr.io). Dapr handles the
integration work: service calls, OAuth2 tokens, retries, messaging, secrets and tracing.
Everything runs on a laptop.

## The scenario

TMF632 is the TM Forum Party Management API. This example implements one flow from it,
New Party Create Account. When a customer signs up, the API:

1. creates the person in the customer master
2. adds their email address
3. assigns them the Portal User role
4. creates their login in the IAM system
5. sends them a verification email

The services are stand-ins for your own systems:

| Service | Stands in for | On Dapr? |
|---|---|---|
| `party-api` | The TMF632 API a team would build (Spring MVC) | Yes |
| `party-registry` | The customer master, a non-TMF API (Spring WebFlux) | Yes |
| `notification` | The service that sends customer emails (Spring WebFlux) | Yes |
| `legacy-crm` | An older CRM that `party-registry` keeps in sync (Spring WebFlux) | No |
| `identity-api` | The IAM system behind an API gateway (WireMock stub) | No |
| `mock-oauth2` | The gateway's token endpoint | No |

`party-api` calls everything over plain HTTP through its Dapr sidecar. OAuth2, retries,
the broker and secrets are YAML in [`resources/`](resources).

![Architecture: party-api calls its Dapr sidecar, which reaches party-registry, identity-api and notification](docs/architecture.png)

## Dapr in two minutes

- **Sidecar.** Each app gets a helper process, `daprd`. The app sends plain HTTP to its
  sidecar on `localhost`, and the sidecar talks to other services, brokers and secret
  stores. On a laptop it's a separate process; in Kubernetes it's a second container in the
  pod.
- **App ID.** Apps find each other by name, such as `party-registry`, not host and port.
- **Components.** YAML files that say which technology does the work, such as Redis or
  Kafka for pub/sub. Change the YAML and the code stays the same.
- **HTTP endpoints.** A name for a service that isn't on Dapr, mapped to its URL in YAML.
  Apps call it through their sidecar like any Dapr app, so it gets the same middleware,
  tracing and resiliency. This is how Dapr apps reach services that haven't moved yet.

| You want to... | The app calls its sidecar at... | Configured in |
|---|---|---|
| Call another service | `localhost:3500/v1.0/invoke/<app-id>/method/<path>` | nothing, the app ID is enough |
| Call a non-Dapr API | `localhost:3500/v1.0/invoke/<endpoint-name>/method/<path>` | [`identity-endpoint.yaml`](resources/common/identity-endpoint.yaml) |
| Publish an event | `DaprMessagingTemplate.send(topic, event)` | [`pubsub.yaml`](resources/redis/pubsub.yaml) |
| Get a secret | the sidecar reads it for you | [`secretstore.yaml`](resources/common/secretstore.yaml) |
| Survive failures | nothing, it applies to every call | [`resiliency.yaml`](resources/common/resiliency.yaml) |

The requests are also in [`requests.http`](requests.http) for IntelliJ or VS Code.

## Set up

You need Docker, Java 17, Maven and the [Dapr CLI](https://docs.dapr.io/getting-started/install-dapr-cli/).

```bash
dapr init
mvn -q -DskipTests package
docker compose -f infra/docker-compose.yaml up -d
```

`dapr init` installs the runtime and starts Redis, Zipkin, placement and scheduler (once per
laptop). Maven builds the apps. Compose starts the non-Dapr services and Kafka.

## Start the apps

```bash
dapr run -f dapr.yaml
```

This starts the three Dapr apps, each with its sidecar, as set in [`dapr.yaml`](dapr.yaml).
Wait until each app logs `Started ...Application`.

To stop them, from any terminal:

```bash
dapr stop -f dapr.yaml
```

## Open the Diagrid Dev Dashboard

```bash
diagrid-dev-dashboard
```

Open http://localhost:9090. It finds the running apps with no setup and shows their
sidecars, components, logs and resiliency policies.

![Applications page: party-api, party-registry and notification, all healthy](docs/dashboard/apps.png)

## Demos

Each demo explains one part of Dapr and how to try it.

1. [What Dapr takes off your plate](demos/1-before-and-after/README.md): the integration
   code a service no longer needs.
2. [OAuth2 without writing OAuth code](demos/2-oauth2/README.md): the sidecar gets and
   adds the gateway token.
3. [Resiliency in YAML](demos/3-resiliency/README.md): retries, timeouts and a circuit
   breaker without Resilience4j.
4. [Swap Redis for Kafka, same code](demos/4-pubsub-kafka/README.md): the broker is a
   YAML file.
5. [Testing with Testcontainers, locally and in CI](demos/5-testing/README.md): an
   integration test that only needs Docker.
6. [Tracing without tracing code](demos/6-tracing/README.md): one trace across Dapr and
   non-Dapr services.
7. [What the sidecar costs](demos/7-sidecar-cost/README.md): the latency and resources the
   sidecar adds.
