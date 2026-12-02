# Before Dapr: the same downstream calls, hand-rolled

What `party-api` would carry if every team wired its own integrations. The Dapr version of
the same calls is
[`Downstream.java`](../party-api/src/main/java/com/singtel/demo/party/Downstream.java): plain
HTTP to the sidecar and one publish. Each section below names the Dapr YAML that replaces it.

## OAuth2 and gateway calls

Replaced by [`oauth2-apigee.yaml`](../resources/common/oauth2-apigee.yaml),
[`secretstore.yaml`](../resources/common/secretstore.yaml) and
[`identity-endpoint.yaml`](../resources/common/identity-endpoint.yaml).

```java
@Configuration
class DownstreamConfig {

  // OAuth2 client-credentials for the gateway: token acquisition, caching, refresh.
  @Bean
  OAuth2AuthorizedClientManager apigeeClients(ClientRegistrationRepository regs,
                                              OAuth2AuthorizedClientService svc) {
    var provider = OAuth2AuthorizedClientProviderBuilder.builder().clientCredentials().build();
    var mgr = new AuthorizedClientServiceOAuth2AuthorizedClientManager(regs, svc);
    mgr.setAuthorizedClientProvider(provider);
    return mgr;
  }

  // Corporate forward proxy + TLS trust store, per environment.
  @Bean
  RestClient identityClient(OAuth2AuthorizedClientManager mgr,
                           @Value("${proxy.host}") String proxyHost,
                           @Value("${proxy.port}") int proxyPort,
                           SslBundles ssl) {
    var http = HttpClient.newBuilder()
        .proxy(ProxySelector.of(new InetSocketAddress(proxyHost, proxyPort)))
        .sslContext(ssl.getBundle("apigee").createSslContext())
        .build();
    var oauth = new OAuth2ClientHttpRequestInterceptor(mgr);
    oauth.setClientRegistrationIdResolver(req -> "apigee");
    return RestClient.builder()
        .baseUrl("https://apigee.internal/identity/v1")
        .requestFactory(new JdkClientHttpRequestFactory(http))
        .requestInterceptor(oauth)
        .build();
  }
}
```

Plus, per service: `spring.security.oauth2.client.registration.apigee.*`, client secret
wiring from Vault, and proxy and trust store settings per environment.

## Retries, timeouts and circuit breakers

Replaced by [`resiliency.yaml`](../resources/common/resiliency.yaml).

```java
@Component
class Downstream {
  // Resilience4j: one block of annotations + application.yaml per downstream.
  @Retry(name = "partyRegistry")
  @CircuitBreaker(name = "partyRegistry", fallbackMethod = "registryUnavailable")
  @TimeLimiter(name = "partyRegistry")
  public void createPerson(Individual party) { /* ... */ }

  @Retry(name = "identity")
  @CircuitBreaker(name = "identity")
  public String createIdentity(String partyId, String email) { /* ... */ }
}
```

Plus a `resilience4j.*` config block per downstream in every service.

## Publishing events to Kafka

Replaced by [`resources/kafka/pubsub.yaml`](../resources/kafka/pubsub.yaml) (or
[`resources/redis/pubsub.yaml`](../resources/redis/pubsub.yaml) locally).

A `KafkaTemplate` plus producer configuration in every service that publishes:
serializers, acks, retries, idempotence and SASL settings, and the broker addresses per
environment.

With Dapr, the rest is YAML under [`resources/`](../resources) that the platform team owns
once for every service.
