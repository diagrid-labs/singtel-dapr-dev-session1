package com.singtel.demo.party;

import com.singtel.demo.party.Tmf632.ContactMedium;
import com.singtel.demo.party.Tmf632.Individual;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Every downstream call goes to the local Dapr sidecar over plain HTTP. No Dapr SDK.
 *
 * <p>Compare with docs/before-dapr.md: no OAuth token client, no proxy config, no
 * Resilience4j annotations, no TLS setup. The sidecar does those, driven by the YAML
 * under resources/.
 */
@Component
public class Downstream {
  private static final ParameterizedTypeReference<Map<String, Object>> JSON = new ParameterizedTypeReference<>() {};
  private static final String REGISTRY = "party-registry";

  private final RestClient sidecar;

  public Downstream(RestClient.Builder builder, @Value("${dapr.http.endpoint}") String daprHttp) {
    // Buffer request bodies so they go out with a Content-Length. Spring's default is chunked
    // transfer, and since Dapr 1.18 the sidecar treats chunked bodies as streams and does not
    // retry them (it can't replay them), so POST/PUT calls would silently skip resiliency.
    this.sidecar = builder.baseUrl(daprHttp)
        .requestFactory(new BufferingClientHttpRequestFactory(new JdkClientHttpRequestFactory()))
        .build();
  }

  // --- party-registry: another Dapr app. Only change from a direct call: base URL + one header.

  public void createPerson(Individual party) {
    sidecar.put().uri("/persons/{id}", party.id())
        .header("dapr-app-id", REGISTRY)
        .body(Map.of("givenName", party.givenName(), "familyName", party.familyName()))
        .retrieve().toBodilessEntity();
  }

  public void addContactMedium(String partyId, ContactMedium medium) {
    sidecar.put().uri("/persons/{id}/contact-media/{type}", partyId, medium.mediumType())
        .header("dapr-app-id", REGISTRY)
        .body(medium)
        .retrieve().toBodilessEntity();
  }

  public void assignRole(String partyId, String role) {
    sidecar.put().uri("/persons/{id}/roles/{role}", partyId, role)
        .header("dapr-app-id", REGISTRY)
        .retrieve().toBodilessEntity();
  }

  public void deletePerson(String partyId) {
    sidecar.delete().uri("/persons/{id}", partyId)
        .header("dapr-app-id", REGISTRY)
        .retrieve().toBodilessEntity();
  }

  // --- identity-api: not a Dapr app, behind Apigee, registered as an HTTPEndpoint.
  //     The bearer token is added by the oauth2-apigee middleware, not by this code.

  public String createIdentity(String partyId, String email) {
    Map<String, Object> created = sidecar.post().uri("/v1.0/invoke/identity-api/method/identities")
        .body(Map.of("partyId", partyId, "email", email))
        .retrieve().body(JSON);
    return String.valueOf(created.get("loginId"));
  }

  public void deleteIdentity(String loginId) {
    sidecar.delete().uri("/v1.0/invoke/identity-api/method/identities/{loginId}", loginId)
        .retrieve().toBodilessEntity();
  }
}
